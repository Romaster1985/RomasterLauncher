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

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.romaster.launcher.R
import com.romaster.launcher.data.AppInfo
import kotlin.math.hypot

class AppIconAdapter(
    private val onClick: (AppInfo, View) -> Unit,
    private val onLongPressArmed: ((AppInfo, View) -> Unit)? = null,
    private val onStartDrag: ((AppInfo, View, MotionEvent) -> Unit)? = null,
    private val onCancelElevate: ((View) -> Unit)? = null,
    private val onHideApp: ((AppInfo) -> Unit)? = null,
    private val onGroupClick: ((String, View) -> Unit)? = null,
    private val onGroupLongPress: ((String, View) -> Unit)? = null,
    private val onStartGroupDrag: ((String, View, MotionEvent) -> Unit)? = null,
    iconSizePx: Int = 0,
    private val columns: Int = 4
) : ListAdapter<AppIconAdapter.Row, RecyclerView.ViewHolder>(DiffCallback()) {

    /** Mutable so host can refresh size after metrics change */
    var iconSizePx: Int = iconSizePx
        private set

    fun updateIconSize(px: Int) {
        if (px <= 0 || px == iconSizePx) return
        iconSizePx = px
        notifyDataSetChanged()
    }

    sealed class Row {
        data class App(val app: AppInfo) : Row()
        data class Header(val letter: String) : Row()
        data class Group(
            val id: String,
            val name: String,
            val icon: android.graphics.drawable.Drawable?,
            val isSmart: Boolean = false,
            val badgeCount: Int = 0
        ) : Row()
    }

    private val handler = Handler(Looper.getMainLooper())

    fun submitAppsWithGroups(
        groups: List<Row.Group>,
        apps: List<AppInfo>,
        alphabetical: Boolean = false
    ) {
        val rows = mutableListOf<Row>()
        if (groups.isNotEmpty()) {
            rows.addAll(groups)
        }
        if (!alphabetical) {
            rows.addAll(apps.map { Row.App(it) })
            submitList(rows)
            return
        }
        var last = ""
        for (app in apps) {
            val letter = app.label.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
            val key = if (letter[0].isLetter()) letter else "#"
            if (key != last) {
                rows.add(Row.Header(key))
                last = key
            }
            rows.add(Row.App(app))
        }
        submitList(rows)
    }

    fun submitApps(apps: List<AppInfo>, alphabetical: Boolean = false, committed: (() -> Unit)? = null) {
        val rows: List<Row> = if (!alphabetical) {
            apps.map { Row.App(it) }
        } else {
            val out = mutableListOf<Row>()
            var last = ""
            for (app in apps) {
                val letter = app.label.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                val key = if (letter[0].isLetter()) letter else "#"
                if (key != last) {
                    out.add(Row.Header(key))
                    last = key
                }
                out.add(Row.App(app))
            }
            out
        }
        if (committed != null) submitList(rows, committed) else submitList(rows)
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is Row.Header -> 1
        else -> 0
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == 1) {
            val tv = TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setPadding(24, 28, 16, 8)
                textSize = 18f
                setTextColor(0xFFFFFFFF.toInt())
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            // Full-span header via GridLayoutManager.SpanSizeLookup is set by host
            object : RecyclerView.ViewHolder(tv) {}
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app_icon, parent, false)
            AppVH(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is Row.Header -> (holder.itemView as TextView).text = row.letter
            is Row.App -> (holder as AppVH).bind(row.app)
            is Row.Group -> (holder as AppVH).bindGroup(row)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is AppVH) {
            holder.resetVisual()
            holder.cancelPending()
        }
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is AppVH) {
            holder.applyIconSize()
            holder.resetVisual()
        }
    }

    inner class AppVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val iconFrame: android.widget.FrameLayout? =
            itemView.findViewById(R.id.iconFrame)
        private val iconImage: ImageView = itemView.findViewById(R.id.iconImage)
        private val iconLabel: TextView = itemView.findViewById(R.id.iconLabel)
        private val touchSlop = ViewConfiguration.get(itemView.context).scaledTouchSlop
        private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        private var downX = 0f
        private var downY = 0f
        private var longPressArmed = false
        private var dragStarted = false
        private var canceledByScroll = false
        private var appRef: AppInfo? = null
        private var pressGen = 0
        private val longPressRunnable = Runnable {
            if (pressGen != longPressGeneration()) return@Runnable
            val app = try {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) (getItem(pos) as? Row.App)?.app else null
            } catch (_: Exception) { null } ?: appRef ?: return@Runnable
            appRef = app
            longPressArmed = true
            itemView.animate().scaleX(1.14f).scaleY(1.14f).translationZ(20f)
                .setDuration(140).setInterpolator(OvershootInterpolator(1.6f)).start()
            itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            itemView.parent?.requestDisallowInterceptTouchEvent(true)
            onLongPressArmed?.invoke(app, itemView)
        }

        fun cancelPending() {
            handler.removeCallbacks(longPressRunnable)
            longPressArmed = false
            dragStarted = false
            canceledByScroll = false
        }

        fun resetVisual() {
            itemView.animate().cancel()
            itemView.scaleX = 1f
            itemView.scaleY = 1f
            itemView.translationZ = 0f
            iconImage.scaleX = 1f
            iconImage.scaleY = 1f
        }

        fun applyIconSize() {
            val size = iconSizePx
            if (size <= 0) return
            val prefs = try {
                com.romaster.launcher.data.LauncherPrefs(itemView.context)
            } catch (_: Exception) { null }
            val frameSz = if (prefs != null) {
                // Always leave room so badges can appear without relayout jump
                BadgeOverlay.frameSize(size, prefs, prefs.badgesEnabled)
            } else size
            iconFrame?.let { frame ->
                val flp = frame.layoutParams
                if (flp.width != frameSz || flp.height != frameSz) {
                    flp.width = frameSz
                    flp.height = frameSz
                    frame.layoutParams = flp
                }
                frame.clipChildren = false
                frame.clipToPadding = false
            }
            val lp = iconImage.layoutParams
            if (lp.width != size || lp.height != size) {
                lp.width = size
                lp.height = size
                if (lp is android.widget.FrameLayout.LayoutParams) {
                    lp.gravity = android.view.Gravity.CENTER
                }
                iconImage.layoutParams = lp
            }
            iconImage.minimumWidth = size
            iconImage.minimumHeight = size
            iconImage.scaleType = ImageView.ScaleType.FIT_CENTER
            iconImage.requestLayout()
        }

        private fun setBadge(count: Int) {
            val frame = iconFrame ?: return
            val size = if (iconSizePx > 0) iconSizePx else iconImage.layoutParams?.width?.takeIf { it > 0 } ?: 52
            val prefs = try {
                com.romaster.launcher.data.LauncherPrefs(itemView.context)
            } catch (_: Exception) { return }
            BadgeOverlay.apply(frame, count, size, prefs)
        }

        fun bindGroup(group: Row.Group) {
            appRef = null
            cancelPending()
            resetVisual()
            iconImage.setImageDrawable(group.icon)
            // Smart folders: plain name, green label (no diamond)
            iconLabel.text = group.name.removePrefix("✦ ").trim()
            iconLabel.setTextColor(
                if (group.isSmart) 0xFF69F0AE.toInt()
                else itemView.context.getColor(R.color.romaster_text_primary)
            )
            applyIconSize()
            setBadge(group.badgeCount)
            itemView.setOnClickListener(null)
            itemView.setOnLongClickListener(null)
            itemView.isClickable = true
            itemView.isLongClickable = false
            // Long-press (finger still) → contextual menu.
            // Move after armed → drag to desktop. Any pre-arm movement cancels.
            val stillSlop = (touchSlop * 0.45f).coerceAtLeast(4f)
            var gDownX = 0f
            var gDownY = 0f
            var gMoved = false
            var gArmed = false
            var gDragStarted = false
            var gGen = longPressGeneration()
            val gArm = Runnable {
                if (gGen != longPressGeneration()) return@Runnable
                if (gMoved) return@Runnable
                gArmed = true
                itemView.animate().scaleX(1.14f).scaleY(1.14f).translationZ(20f)
                    .setDuration(140).setInterpolator(OvershootInterpolator(1.6f)).start()
                itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                itemView.parent?.requestDisallowInterceptTouchEvent(true)
                onGroupLongPress?.invoke(group.id, itemView)
            }
            itemView.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        gDownX = event.x
                        gDownY = event.y
                        gMoved = false
                        gArmed = false
                        gDragStarted = false
                        gGen = longPressGeneration()
                        handler.removeCallbacks(gArm)
                        handler.postDelayed(gArm, longPressTimeout)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dist = hypot((event.x - gDownX).toDouble(), (event.y - gDownY).toDouble()).toFloat()
                        if (!gArmed && dist > stillSlop) {
                            gMoved = true
                            handler.removeCallbacks(gArm)
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                            return@setOnTouchListener false
                        }
                        if (gArmed && !gDragStarted && dist > touchSlop) {
                            gDragStarted = true
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            onStartGroupDrag?.invoke(group.id, v, event)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        handler.removeCallbacks(gArm)
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        when {
                            gDragStarted -> { /* drag ends via host */ }
                            gArmed -> {
                                // Menu already shown; keep slight elevate until host dismisses
                            }
                            !gMoved -> {
                                // Tap → open group (host runs icon click anim; do NOT resetVisual here)
                                onGroupClick?.invoke(group.id, itemView)
                            }
                            else -> resetVisual()
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(gArm)
                        gArmed = false
                        gDragStarted = false
                        gMoved = true
                        resetVisual()
                        onCancelElevate?.invoke(v)
                        true
                    }
                    else -> false
                }
            }
        }

        fun bind(app: AppInfo) {
            appRef = app
            cancelPending()
            resetVisual()
            val size = iconSizePx
            val cache = try {
                (itemView.context.applicationContext as? com.romaster.launcher.RomasterApp)?.iconCache
            } catch (_: Exception) { null }
            val baseKey = "app:${app.packageName}/${app.activityName}"
            val scaled = try {
                cache?.getScaled(baseKey, app.icon, size)
            } catch (_: Exception) { null }
            val baseIcon = scaled ?: app.icon
            iconImage.setImageDrawable(baseIcon)
            iconLabel.text = app.label
            iconLabel.setTextColor(itemView.context.getColor(R.color.romaster_text_primary))
            applyIconSize()
            val badgeCount = try {
                val p = com.romaster.launcher.data.LauncherPrefs(itemView.context)
                if (p.badgesEnabled) com.romaster.launcher.data.BadgeStore.get(app.packageName) else 0
            } catch (_: Exception) { 0 }
            setBadge(badgeCount)

            itemView.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.x
                        downY = event.y
                        longPressArmed = false
                        dragStarted = false
                        canceledByScroll = false
                        // CRITICAL: refresh generation on every DOWN. cancelAllPendingLongPresses()
                        // bumps pendingCancelGeneration after the first drawer drag; if pressGen
                        // stays at 0 the longPressRunnable is permanently ignored and drag dies.
                        pressGen = longPressGeneration()
                        // Let RecyclerView handle nested scroll; claim only after long-press
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        handler.removeCallbacks(longPressRunnable)
                        handler.postDelayed(longPressRunnable, longPressTimeout)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dist = hypot((event.x - downX).toDouble(), (event.y - downY).toDouble()).toFloat()
                        // Cancel long-press timer on any small movement (swipe ≠ long-press)
                        val stillSlop = (touchSlop * 0.45f).coerceAtLeast(4f)
                        if (!longPressArmed && dist > stillSlop) {
                            handler.removeCallbacks(longPressRunnable)
                        }
                        // Higher threshold to hand off to RecyclerView scroll
                        val scrollSlop = touchSlop * 1.35f
                        if (!longPressArmed && dist > scrollSlop) {
                            canceledByScroll = true
                            handler.removeCallbacks(longPressRunnable)
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                            return@setOnTouchListener false
                        }
                        if (longPressArmed && !dragStarted && !canceledByScroll && dist > touchSlop) {
                            // Prefer not to drag when movement is mostly vertical (drawer close)
                            val dy = event.y - downY
                            val dx = event.x - downX
                            if (kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.2f) {
                                handler.removeCallbacks(longPressRunnable)
                                return@setOnTouchListener false
                            }
                            dragStarted = true
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            val dragApp = try {
                                val pos = bindingAdapterPosition
                                if (pos != RecyclerView.NO_POSITION) (getItem(pos) as? Row.App)?.app else null
                            } catch (_: Exception) { null } ?: app
                            onStartDrag?.invoke(dragApp, v, event)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        handler.removeCallbacks(longPressRunnable)
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        val dist = hypot((event.x - downX).toDouble(), (event.y - downY).toDouble()).toFloat()
                        // Prefer live adapter item so filtered/recycled rows stay correct
                        val liveApp = try {
                            val pos = bindingAdapterPosition
                            if (pos != RecyclerView.NO_POSITION) {
                                (getItem(pos) as? Row.App)?.app
                            } else null
                        } catch (_: Exception) { null } ?: app
                        when {
                            dragStarted -> {}
                            longPressArmed -> {
                                // keep elevated for menu
                            }
                            !canceledByScroll && dist <= touchSlop -> onClick(liveApp, itemView)
                            else -> {
                                resetVisual()
                                onCancelElevate?.invoke(v)
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        cancelPending()
                        resetVisual()
                        onCancelElevate?.invoke(v)
                        true
                    }
                    else -> false
                }
            }
        }
    }

    private var pendingCancelGeneration = 0

    /** Abort every pending long-press timer so drawer-close swipes never arm menus/drags. */
    fun cancelAllPendingLongPresses() {
        pendingCancelGeneration++
    }

    fun longPressGeneration(): Int = pendingCancelGeneration

    private class DiffCallback : DiffUtil.ItemCallback<Row>() {
        override fun areItemsTheSame(old: Row, new: Row): Boolean = when {
            old is Row.Header && new is Row.Header -> old.letter == new.letter
            old is Row.App && new is Row.App -> old.app.uniqueId == new.app.uniqueId
            old is Row.Group && new is Row.Group -> old.id == new.id
            else -> false
        }
        override fun areContentsTheSame(old: Row, new: Row): Boolean = old == new
    }
}
