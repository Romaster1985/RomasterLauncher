/*
 * Copyright 2025-2026 Román Ignacio Romero (Romaster)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.romaster.launcher.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import com.romaster.launcher.data.ActionKind
import com.romaster.launcher.data.AssignKind
import com.romaster.launcher.data.ConditionKind
import com.romaster.launcher.data.ConnectorKind
import com.romaster.launcher.data.FormulaTriggerEval
import com.romaster.launcher.data.ReactionBlock
import com.romaster.launcher.data.ReactionBlockType
import com.romaster.launcher.data.ReactionGlobalsStore
import com.romaster.launcher.data.ReactionRecipe
import com.romaster.launcher.data.TriggerKind
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runtime for IMG/GIF widget reactions.
 *
 * Sequencing rules:
 * - A [ConnectorKind.DO] between two action/assign cards means sequential:
 *   the next card starts only after the previous stage finishes.
 * - Without a DO connector between action/assign cards, they share a stage and
 *   run in parallel; the following stage waits for all of them.
 */
class ReactionEngine {

    /** Active recipe runs per view (allows true parallel recipes on same widget). */
    private val runningCounts: MutableMap<Int, Int> =
        Collections.synchronizedMap(mutableMapOf())

    /** Animators started on a target — cancelled by RESET or when formula goes false. */
    private val activeAnims: MutableMap<Int, MutableList<Animator>> =
        Collections.synchronizedMap(mutableMapOf())

    private var pendingAfterRun: MutableList<() -> Unit> = mutableListOf()

    fun isBusy(target: View): Boolean =
        (runningCounts[System.identityHashCode(target)] ?: 0) > 0

    fun clearAllRunning() {
        runningCounts.clear()
        synchronized(activeAnims) {
            activeAnims.values.forEach { list -> list.forEach { try { it.cancel() } catch (_: Exception) {} } }
            activeAnims.clear()
        }
    }

    fun hasActiveAnims(target: View): Boolean {
        val key = System.identityHashCode(target)
        synchronized(activeAnims) {
            return !activeAnims[key].isNullOrEmpty()
        }
    }

    /** Stop all reaction animators on [target] (hue roll, scale, etc.). */
    fun cancelAnimsOn(target: View) {
        val key = System.identityHashCode(target)
        val list = synchronized(activeAnims) { activeAnims.remove(key) } ?: return
        for (a in list) {
            try { a.cancel() } catch (_: Exception) {}
        }
        try { target.animate().cancel() } catch (_: Exception) {}
    }

    private fun trackAnim(target: View, anim: Animator) {
        val key = System.identityHashCode(target)
        synchronized(activeAnims) {
            activeAnims.getOrPut(key) { mutableListOf() }.add(anim)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                synchronized(activeAnims) {
                    activeAnims[key]?.remove(animation)
                }
            }
            override fun onAnimationCancel(animation: Animator) {
                synchronized(activeAnims) {
                    activeAnims[key]?.remove(animation)
                }
            }
        })
    }

    fun runWhenIdle(block: () -> Unit) {
        if (runningCounts.isEmpty()) {
            block()
        } else {
            synchronized(pendingAfterRun) { pendingAfterRun.add(block) }
        }
    }

    private fun beginRun(key: Int) {
        synchronized(runningCounts) {
            runningCounts[key] = (runningCounts[key] ?: 0) + 1
        }
    }

    private fun endRun(key: Int) {
        synchronized(runningCounts) {
            val n = (runningCounts[key] ?: 1) - 1
            if (n <= 0) runningCounts.remove(key) else runningCounts[key] = n
        }
        flushPending()
    }

    private fun flushPending() {
        if (runningCounts.isNotEmpty()) return
        val jobs: List<() -> Unit>
        synchronized(pendingAfterRun) {
            jobs = pendingAfterRun.toList()
            pendingAfterRun.clear()
        }
        jobs.forEach {
            try { it() } catch (_: Exception) {}
        }
    }

    fun handleTrigger(
        context: Context,
        recipes: List<ReactionRecipe>,
        trigger: TriggerKind,
        target: View,
        currentPage: Int,
        batteryPct: Int,
        openApp: (packageName: String, activityName: String) -> Unit,
        openShortcut: (packageName: String, shortcutId: String) -> Unit,
        onTransformSettled: ((View) -> Unit)? = null,
        /** When set, only this recipe id runs (used for formula rising-edge). */
        onlyRecipeId: String? = null,
        /** When set with multi-trigger recipes, only this trigger block id runs. */
        onlyTriggerBlockId: String? = null
    ) {
        val key = System.identityHashCode(target)

        // A single recipe may contain several Trigger cards (e.g. play → hue,
        // stop → reset). Each TRIGGER starts an independent segment.
        val matchedStages = ArrayList<List<List<ReactionBlock>>>()
        for (recipe in recipes) {
            if (!recipe.enabled) continue
            if (onlyRecipeId != null && recipe.id != onlyRecipeId) continue
            val segments = splitByTriggers(recipe.blocks)
            for (seg in segments) {
                if (onlyTriggerBlockId != null && seg.trigger.id != onlyTriggerBlockId) continue
                if (seg.trigger.triggerKind != trigger) continue
                if (trigger == TriggerKind.GLOBAL_BOOL) {
                    val gKey = seg.trigger.conditionGlobalKey
                    if (gKey.isBlank()) continue
                    val expected = seg.trigger.conditionBoolValue
                    if (ReactionGlobalsStore.getBool(context, gKey, false) != expected) continue
                }
                if (trigger == TriggerKind.FORMULA) {
                    if (seg.trigger.triggerFormula.isBlank()) continue
                    if (!FormulaTriggerEval.isTruthy(context, seg.trigger.triggerFormula)) continue
                }
                // Conditions in this segment only (not other segments' bodies)
                val logicBlocks = listOf(seg.trigger) + seg.body
                if (!evalLogic(context, logicBlocks, currentPage, batteryPct)) continue
                val stages = buildStages(seg.body)
                if (stages.isEmpty()) continue
                matchedStages.add(stages)
            }
        }
        if (matchedStages.isEmpty()) return

        for (stages in matchedStages) {
            beginRun(key)
            // Props touched by THIS segment only — Reset must not wipe a parallel recipe.
            val touched = mutableSetOf<String>()
            runStages(context, stages, 0, target, openApp, openShortcut, touched) {
                try { onTransformSettled?.invoke(target) } catch (_: Exception) {}
                endRun(key)
            }
        }
    }

    private data class TriggerSegment(
        val trigger: ReactionBlock,
        val body: List<ReactionBlock>
    )

    /**
     * Split blocks into segments: each TRIGGER followed by the body until the next TRIGGER.
     * Allows play→hue and stop→reset in the same Animation recipe.
     */
    private fun splitByTriggers(blocks: List<ReactionBlock>): List<TriggerSegment> {
        val out = mutableListOf<TriggerSegment>()
        var i = 0
        while (i < blocks.size) {
            if (blocks[i].type != ReactionBlockType.TRIGGER) {
                i++
                continue
            }
            val trig = blocks[i]
            i++
            val body = mutableListOf<ReactionBlock>()
            while (i < blocks.size && blocks[i].type != ReactionBlockType.TRIGGER) {
                body.add(blocks[i])
                i++
            }
            out.add(TriggerSegment(trig, body))
        }
        return out
    }

    /**
     * Groups ACTION/ASSIGN into stages separated by DO connectors.
     * Example: Fade -DO- Reset -DO- Assign → 3 sequential stages.
     * Fade + Reset (no DO) → 1 parallel stage with both.
     */
    private fun buildStages(blocks: List<ReactionBlock>): List<List<ReactionBlock>> {
        val stages = mutableListOf<MutableList<ReactionBlock>>()
        var current = mutableListOf<ReactionBlock>()
        var forceNewStage = false
        for (b in blocks) {
            when (b.type) {
                ReactionBlockType.ACTION, ReactionBlockType.ASSIGN -> {
                    if (forceNewStage && current.isNotEmpty()) {
                        stages.add(current)
                        current = mutableListOf()
                    }
                    forceNewStage = false
                    current.add(b)
                }
                ReactionBlockType.CONNECTOR -> {
                    if (b.connectorKind == ConnectorKind.DO && current.isNotEmpty()) {
                        // DO after actions: close stage; next action starts a new stage
                        stages.add(current)
                        current = mutableListOf()
                        forceNewStage = true
                    }
                }
                else -> { /* triggers / conditions ignored for stages */ }
            }
        }
        if (current.isNotEmpty()) stages.add(current)
        return stages
    }

    private fun runStages(
        context: Context,
        stages: List<List<ReactionBlock>>,
        index: Int,
        target: View,
        openApp: (String, String) -> Unit,
        openShortcut: (String, String) -> Unit,
        touched: MutableSet<String>,
        onDone: () -> Unit
    ) {
        if (index >= stages.size) {
            onDone()
            return
        }
        val stage = stages[index]
        if (stage.isEmpty()) {
            runStages(context, stages, index + 1, target, openApp, openShortcut, touched, onDone)
            return
        }
        val remaining = AtomicInteger(stage.size)
        val proceed = {
            if (remaining.decrementAndGet() == 0) {
                runStages(context, stages, index + 1, target, openApp, openShortcut, touched, onDone)
            }
        }
        for (step in stage) {
            when (step.type) {
                ReactionBlockType.ASSIGN -> {
                    applyAssign(context, step)
                    proceed()
                }
                ReactionBlockType.ACTION -> {
                    runAction(context, step, target, openApp, openShortcut, touched) { proceed() }
                }
                else -> proceed()
            }
        }
    }

    private fun evalLogic(
        context: Context,
        blocks: List<ReactionBlock>,
        page: Int,
        battery: Int
    ): Boolean {
        val conditions = mutableListOf<Pair<ConnectorKind, ReactionBlock>>()
        var pendingConnector = ConnectorKind.AND
        for (b in blocks) {
            when (b.type) {
                ReactionBlockType.CONNECTOR -> {
                    if (b.connectorKind == ConnectorKind.AND || b.connectorKind == ConnectorKind.OR) {
                        pendingConnector = b.connectorKind
                    }
                }
                ReactionBlockType.CONDITION -> {
                    conditions.add(pendingConnector to b)
                    pendingConnector = ConnectorKind.AND
                }
                else -> {}
            }
        }
        if (conditions.isEmpty()) return true
        var acc = true
        var first = true
        for ((conn, block) in conditions) {
            val ok = evalCondition(context, block, page, battery)
            if (first) {
                acc = ok
                first = false
            } else when (conn) {
                ConnectorKind.OR -> acc = acc || ok
                ConnectorKind.AND, ConnectorKind.DO -> acc = acc && ok
            }
        }
        return acc
    }

    private fun evalCondition(
        context: Context,
        b: ReactionBlock,
        page: Int,
        battery: Int
    ): Boolean {
        return when (b.conditionKind) {
            ConditionKind.ALWAYS_TRUE -> true
            ConditionKind.GLOBAL_BOOL_EQ ->
                ReactionGlobalsStore.getBool(context, b.conditionGlobalKey, false) == b.conditionBoolValue
            ConditionKind.GLOBAL_BOOL_NEQ ->
                ReactionGlobalsStore.getBool(context, b.conditionGlobalKey, false) != b.conditionBoolValue
            ConditionKind.PAGE_EQ -> page == b.conditionNumber.toInt()
            ConditionKind.PAGE_GTE -> page >= b.conditionNumber.toInt()
            ConditionKind.PAGE_LTE -> page <= b.conditionNumber.toInt()
            ConditionKind.BATTERY_GTE -> battery >= b.conditionNumber.toInt()
        }
    }

    private fun applyAssign(context: Context, b: ReactionBlock) {
        when (b.assignKind) {
            AssignKind.GLOBAL_BOOL ->
                ReactionGlobalsStore.setBool(context, b.assignKey, b.assignBoolValue)
            AssignKind.TOGGLE_GLOBAL_BOOL -> {
                val key = b.assignKey
                if (key.isNotBlank()) {
                    val cur = ReactionGlobalsStore.getBool(context, key, false)
                    ReactionGlobalsStore.setBool(context, key, !cur)
                }
            }
            AssignKind.GLOBAL_INT, AssignKind.GLOBAL_FLOAT -> {}
        }
    }

    private fun runAction(
        context: Context,
        b: ReactionBlock,
        target: View,
        openApp: (String, String) -> Unit,
        openShortcut: (String, String) -> Unit,
        touched: MutableSet<String>,
        onEnd: () -> Unit
    ) {
        // Ensure callback always runs even if view is detached mid-animation
        val safeEnd = {
            try { onEnd() } catch (_: Exception) {}
        }
        when (b.actionKind) {
            ActionKind.OPEN_APP -> {
                if (b.actionPackage.isNotBlank()) openApp(b.actionPackage, b.actionActivity)
                safeEnd()
            }
            ActionKind.LAUNCH_SHORTCUT -> {
                if (b.actionPackage.isNotBlank() && b.actionShortcutId.isNotBlank()) {
                    openShortcut(b.actionPackage, b.actionShortcutId)
                }
                safeEnd()
            }
            ActionKind.RESET_TRANSFORM -> {
                // Stop infinite hue/scale/etc. before snapping back
                cancelAnimsOn(target)
                // Only restore properties THIS recipe changed — leave parallel recipes alone.
                val propsToReset = if (touched.isEmpty()) {
                    // Nothing recorded yet (reset-only recipe): full reset as before
                    setOf("translationX", "translationY", "rotation", "scaleX", "scaleY", "alpha", "hue")
                } else {
                    touched.toSet()
                }
                if (!target.isAttachedToWindow) {
                    if ("translationX" in propsToReset) target.translationX = 0f
                    if ("translationY" in propsToReset) target.translationY = 0f
                    if ("rotation" in propsToReset) target.rotation = 0f
                    if ("scaleX" in propsToReset || "scaleY" in propsToReset) {
                        target.scaleX = 1f
                        target.scaleY = 1f
                    }
                    if ("alpha" in propsToReset) target.alpha = 1f
                    if ("hue" in propsToReset) {
                        try { target.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Exception) {}
                        findAllImages(target).forEach { try { it.colorFilter = null } catch (_: Exception) {} }
                    }
                    safeEnd()
                    return
                }
                var dist = 0.001f
                if ("translationX" in propsToReset) dist = maxOf(dist, kotlin.math.abs(target.translationX))
                if ("translationY" in propsToReset) dist = maxOf(dist, kotlin.math.abs(target.translationY))
                if ("rotation" in propsToReset) dist = maxOf(dist, kotlin.math.abs(target.rotation))
                if ("scaleX" in propsToReset || "scaleY" in propsToReset) {
                    dist = maxOf(dist, kotlin.math.abs(target.scaleX - 1f) * 100f)
                }
                if ("alpha" in propsToReset) dist = maxOf(dist, kotlin.math.abs(target.alpha - 1f) * 100f)
                val resetDur = durationForDistance(dist, b)
                val inter = interpolatorFor(b)
                val anims = mutableListOf<ObjectAnimator>()
                if ("translationX" in propsToReset) anims.add(ObjectAnimator.ofFloat(target, "translationX", 0f))
                if ("translationY" in propsToReset) anims.add(ObjectAnimator.ofFloat(target, "translationY", 0f))
                if ("rotation" in propsToReset) anims.add(ObjectAnimator.ofFloat(target, "rotation", 0f))
                if ("alpha" in propsToReset) anims.add(ObjectAnimator.ofFloat(target, "alpha", 1f))
                val needScale = "scaleX" in propsToReset || "scaleY" in propsToReset
                if (anims.isEmpty() && !needScale) {
                    if ("hue" in propsToReset) {
                        try { target.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Exception) {}
                        findAllImages(target).forEach { try { it.colorFilter = null } catch (_: Exception) {} }
                    }
                    safeEnd()
                    return
                }
                val done = java.util.concurrent.atomic.AtomicBoolean(false)
                val finish = {
                    if (done.compareAndSet(false, true)) {
                        if ("hue" in propsToReset) {
                            try { target.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Exception) {}
                            findAllImages(target).forEach { try { it.colorFilter = null } catch (_: Exception) {} }
                        }
                        touched.removeAll(propsToReset)
                        safeEnd()
                    }
                }
                val listener = object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = finish()
                    override fun onAnimationCancel(animation: Animator) = finish()
                }
                var started = false
                anims.forEachIndexed { i, anim ->
                    anim.duration = resetDur
                    anim.interpolator = inter
                    if (i == 0) anim.addListener(listener)
                    anim.start()
                    started = true
                }
                // Uniform scale restore (same value on X and Y every frame)
                if (needScale) {
                    val from = (target.scaleX + target.scaleY) / 2f
                    val scaleAnim = ValueAnimator.ofFloat(from, 1f)
                    scaleAnim.duration = resetDur
                    scaleAnim.interpolator = inter
                    scaleAnim.addUpdateListener { va ->
                        val v = va.animatedValue as Float
                        target.scaleX = v
                        target.scaleY = v
                    }
                    if (!started) scaleAnim.addListener(listener)
                    scaleAnim.start()
                }
            }
            ActionKind.HUE_ROLL -> { touched.add("hue"); runHueRoll(target, b, safeEnd) }
            ActionKind.TRANSLATE_X -> { touched.add("translationX"); animateProp(target, "translationX", b.actionValue, b, safeEnd) }
            ActionKind.TRANSLATE_Y -> { touched.add("translationY"); animateProp(target, "translationY", b.actionValue, b, safeEnd) }
            ActionKind.ROTATE -> { touched.add("rotation"); animateProp(target, "rotation", target.rotation + b.actionValue, b, safeEnd) }
            ActionKind.SCALE -> {
                touched.add("scaleX"); touched.add("scaleY")
                // Single ValueAnimator drives both axes every frame → no X/Y desync.
                val from = (target.scaleX + target.scaleY) / 2f
                val to = b.actionValue
                val dist = kotlin.math.abs(to - from).coerceAtLeast(0.001f)
                val dur = durationForDistance(dist * 100f, b)
                val anim = ValueAnimator.ofFloat(from, to)
                anim.duration = dur
                anim.interpolator = interpolatorFor(b)
                anim.addUpdateListener { va ->
                    val v = va.animatedValue as Float
                    target.scaleX = v
                    target.scaleY = v
                }
                anim.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = safeEnd()
                    override fun onAnimationCancel(animation: Animator) = safeEnd()
                })
                trackAnim(target, anim)
                anim.start()
            }
            ActionKind.ALPHA -> { touched.add("alpha"); animateProp(target, "alpha", b.actionValue.coerceIn(0f, 1f), b, safeEnd) }
        }
    }

    private fun runHueRoll(target: View, b: ReactionBlock, onEnd: () -> Unit) {
        // Apply hue to the WHOLE target (assembled frame+cover, modular text, etc.),
        // not only the first ImageView child.
        val images = findAllImages(target)
        val layerPaint = android.graphics.Paint()
        val speed = b.actionSpeed.coerceAtLeast(1f)
        val cycleMs = (360f / speed * 1000f).toLong().coerceIn(120L, 20000L)
        val loops = b.actionLoopCount
        val matrix = ColorMatrix()
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = cycleMs
        anim.interpolator = interpolatorFor(b)
        if (loops < 0) {
            anim.repeatCount = ValueAnimator.INFINITE
        } else {
            anim.repeatCount = (loops - 1).coerceAtLeast(0)
        }
        fun applyHue(degrees: Float) {
            setHue(matrix, degrees)
            val cf = ColorMatrixColorFilter(matrix)
            layerPaint.colorFilter = cf
            try {
                // One hardware layer on the root tints frame + cover + modular text together
                target.setLayerType(View.LAYER_TYPE_HARDWARE, layerPaint)
            } catch (_: Exception) {
                for (img in images) {
                    try { img.colorFilter = cf } catch (_: Exception) {}
                }
            }
        }
        fun clearHue() {
            try { target.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Exception) {}
            for (img in images) {
                try { img.colorFilter = null } catch (_: Exception) {}
            }
        }
        anim.addUpdateListener { va ->
            val t = va.animatedFraction
            val hue = if (t <= 0.5f) t * 2f * 180f else -180f + (t - 0.5f) * 2f * 180f
            applyHue(hue)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (loops >= 0) {
                    clearHue()
                    onEnd()
                }
            }
            override fun onAnimationCancel(animation: Animator) {
                clearHue()
                onEnd()
            }
        })
        trackAnim(target, anim)
        if (loops < 0) {
            anim.start()
            target.postDelayed({ onEnd() }, 16L)
        } else {
            anim.start()
        }
    }

    private fun setHue(cm: ColorMatrix, degrees: Float) {
        val cosVal = Math.cos(Math.toRadians(degrees.toDouble())).toFloat()
        val sinVal = Math.sin(Math.toRadians(degrees.toDouble())).toFloat()
        val mat = floatArrayOf(
            0.213f + cosVal * 0.787f - sinVal * 0.213f,
            0.715f - cosVal * 0.715f - sinVal * 0.715f,
            0.072f - cosVal * 0.072f + sinVal * 0.928f,
            0f, 0f,
            0.213f - cosVal * 0.213f + sinVal * 0.143f,
            0.715f + cosVal * 0.285f + sinVal * 0.140f,
            0.072f - cosVal * 0.072f - sinVal * 0.283f,
            0f, 0f,
            0.213f - cosVal * 0.213f - sinVal * 0.787f,
            0.715f - cosVal * 0.715f + sinVal * 0.715f,
            0.072f + cosVal * 0.928f + sinVal * 0.072f,
            0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        cm.set(mat)
    }

    private fun findImage(root: View): ImageView? {
        if (root is ImageView) return root
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) {
                findImage(root.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun findAllImages(root: View): List<ImageView> {
        val out = mutableListOf<ImageView>()
        fun walk(v: View) {
            if (v is ImageView) out.add(v)
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
        return out
    }

    private fun animateProp(
        target: View,
        prop: String,
        value: Float,
        b: ReactionBlock,
        onEnd: () -> Unit
    ) {
        val current = when (prop) {
            "translationX" -> target.translationX
            "translationY" -> target.translationY
            "rotation" -> target.rotation
            "alpha" -> target.alpha
            "scaleX" -> target.scaleX
            else -> 0f
        }
        // Alpha/scale are small ranges — scale distance so speed units feel similar
        val rawDist = kotlin.math.abs(value - current)
        val dist = when (prop) {
            "alpha" -> rawDist * 100f
            "scaleX", "scaleY" -> rawDist * 100f
            else -> rawDist
        }.coerceAtLeast(0.001f)
        val dur = durationForDistance(dist, b)
        val anim = ObjectAnimator.ofFloat(target, prop, value)
        anim.duration = dur
        anim.interpolator = interpolatorFor(b)
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) = onEnd()
            override fun onAnimationCancel(animation: Animator) = onEnd()
        })
        trackAnim(target, anim)
        anim.start()
    }

    /**
     * Duration from distance + speed (+ optional accel).
     * speed: units/second (px/s, deg/s, …)
     * accel: units/s² — if |accel|≈0 uses t = d/v; else solves d = v0·t + ½·a·t² with v0 = speed.
     */
    private fun durationForDistance(distance: Float, b: ReactionBlock): Long {
        val d = kotlin.math.abs(distance).coerceAtLeast(0.001f)
        val v = kotlin.math.abs(b.actionSpeed).coerceAtLeast(1f)
        val a = b.actionAccel
        val tSec = if (kotlin.math.abs(a) < 0.01f) {
            d / v
        } else {
            // ½ a t² + v t - d = 0  →  t = (-v ± sqrt(v² + 2 a d)) / a
            val disc = v * v + 2f * a * d
            if (disc <= 0f) {
                d / v
            } else {
                val sqrtDisc = kotlin.math.sqrt(disc)
                val t1 = (-v + sqrtDisc) / a
                val t2 = (-v - sqrtDisc) / a
                val candidates = listOf(t1, t2).filter { it > 0.001f }
                candidates.minOrNull() ?: (d / v)
            }
        }
        return (tSec * 1000f).toLong().coerceIn(50L, 30000L)
    }

    private fun interpolatorFor(b: ReactionBlock): android.view.animation.Interpolator {
        val a = b.actionAccel
        return when {
            a > 0.01f -> {
                // Stronger accel → steeper accelerate curve
                val factor = (1f + kotlin.math.abs(a) / 500f).coerceIn(1f, 4f)
                AccelerateInterpolator(factor)
            }
            a < -0.01f -> {
                val factor = (1f + kotlin.math.abs(a) / 500f).coerceIn(1f, 4f)
                DecelerateInterpolator(factor)
            }
            else -> LinearInterpolator()
        }
    }
}
