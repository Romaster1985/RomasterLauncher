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

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Container that hosts multiple AppWidgetHostViews as pages of a stack.
 * Swipe (vertical by default, or horizontal) cycles pages with infinite loop.
 * Empty state shows a large + button.
 *
 * Touch policy:
 * - When the user starts a swipe in the stack direction, we requestDisallowIntercept
 *   so the desktop page swipe / drawer does not steal the gesture.
 * - Short taps are forwarded to the current page's host view.
 * - Long-press is left to the outer wrap in HomeActivity (same as normal widgets).
 */
class RomasterWidgetStackView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    /** Pages currently attached (host views or placeholders). Index = page order. */
    private val pages = mutableListOf<View>()

    var currentPage: Int = 0
        private set

    /** true = vertical swipe (Action Launcher style); false = horizontal */
    var swipeVertical: Boolean = true

    /** Same keys as desktop pageTransition: simple, cube, hinge, swing, … */
    var transitionEffect: String = "simple"

    /** When true (long-press menu / drag), refuse to start page swipes. */
    var pagingLocked: Boolean = false

    /** Called when the user taps the empty-state + button */
    var onAddClick: (() -> Unit)? = null

    /** Called after a successful page change (for persisting stackCurrentPage) */
    var onPageChanged: ((Int) -> Unit)? = null

    /** Called as soon as a page-swipe is recognized (cancel long-press menus). */
    var onPagingStarted: (() -> Unit)? = null

    /** Called when the paging gesture ends (UP/CANCEL or settle). */
    var onPagingEnded: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val pageIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var tracking = false
    private var settled = true
    private var dragOffset = 0f
    private var pageAnimator: ValueAnimator? = null

    private var emptyView: View? = null

    init {
        clipChildren = true
        clipToPadding = true
        setWillNotDraw(false)
    }

    // ── Public API ──────────────────────────────────────────────────────────

    fun setPages(newPages: List<View>, startPage: Int = 0) {
        // Detach old
        for (p in pages) {
            (p.parent as? ViewGroup)?.removeView(p)
        }
        pages.clear()
        removeAllViews()
        emptyView = null

        if (newPages.isEmpty()) {
            showEmptyState()
            currentPage = 0
            return
        }

        for (v in newPages) {
            (v.parent as? ViewGroup)?.removeView(v)
            pages.add(v)
            addView(
                v,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            )
            v.visibility = View.INVISIBLE
        }
        currentPage = startPage.coerceIn(0, pages.lastIndex)
        settleImmediate()
        invalidate()
    }

    fun pageCount(): Int = pages.size

    fun isEmpty(): Boolean = pages.isEmpty()

    fun setSwipeOrientation(vertical: Boolean) {
        if (swipeVertical == vertical) return
        swipeVertical = vertical
        settleImmediate()
        invalidate()
    }

    // ── Empty state ─────────────────────────────────────────────────────────

    private fun showEmptyState() {
        val d = density
        val container = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            background = GradientDrawable().apply {
                cornerRadius = 16f * d
                setColor(0x22FFFFFF)
                setStroke((1.5f * d).toInt(), 0x44FFFFFF)
            }
        }
        val plus = TextView(context).apply {
            text = "+"
            textSize = 42f
            setTextColor(0xCCFFFFFF.toInt())
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(
                (72 * d).toInt(),
                (72 * d).toInt(),
                Gravity.CENTER
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x33FFFFFF)
            }
            setOnClickListener { onAddClick?.invoke() }
        }
        val label = TextView(context).apply {
            text = "Administrar Widgets"
            textSize = 13f
            setTextColor(0xAAFFFFFF.toInt())
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                topMargin = (48 * d).toInt()
            }
        }
        container.addView(plus)
        container.addView(label)
        // Make whole area clickable too
        container.setOnClickListener { onAddClick?.invoke() }
        emptyView = container
        addView(container)
    }

    // ── Layout / draw ───────────────────────────────────────────────────────

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!settled) applyDragOffset(dragOffset)
        else settleImmediate()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        drawPageIndicators(canvas)
    }

    private fun drawPageIndicators(canvas: Canvas) {
        val n = pages.size
        if (n <= 1) return
        val d = density
        val r = 3.2f * d
        val gap = 8f * d
        val total = n * (r * 2) + (n - 1) * gap
        if (swipeVertical) {
            // dots on the right edge, centered vertically
            val cx = width - 10f * d
            var cy = (height - total) / 2f + r
            for (i in 0 until n) {
                pageIndicatorPaint.color = if (i == currentPage) 0xEEFFFFFF.toInt() else 0x55FFFFFF
                canvas.drawCircle(cx, cy, r, pageIndicatorPaint)
                cy += r * 2 + gap
            }
        } else {
            // dots at the bottom, centered horizontally
            val cy = height - 10f * d
            var cx = (width - total) / 2f + r
            for (i in 0 until n) {
                pageIndicatorPaint.color = if (i == currentPage) 0xEEFFFFFF.toInt() else 0x55FFFFFF
                canvas.drawCircle(cx, cy, r, pageIndicatorPaint)
                cx += r * 2 + gap
            }
        }
    }

    // ── Paging math ─────────────────────────────────────────────────────────

    private fun settleImmediate() {
        settled = true
        dragOffset = 0f
        val w = width
        val h = height
        for (i in pages.indices) {
            val v = pages[i]
            v.visibility = View.VISIBLE
            v.rotation = 0f
            v.rotationX = 0f
            v.rotationY = 0f
            v.scaleX = 1f
            v.scaleY = 1f
            v.translationZ = 0f
            v.elevation = 0f
            v.pivotX = w / 2f
            v.pivotY = h / 2f
            if (swipeVertical) {
                v.translationX = 0f
                v.translationY = ((i - currentPage) * h).toFloat()
            } else {
                v.translationY = 0f
                v.translationX = ((i - currentPage) * w).toFloat()
            }
            // Fully hide non-current pages — avoids a translucent flash when effects end
            v.alpha = if (i == currentPage) 1f else 0f
        }
        invalidate()
    }

    private fun applyDragOffset(offset: Float) {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        val size = if (swipeVertical) h else w
        val effect = transitionEffect.ifBlank { "simple" }
        // Strong perspective so 3D rotations read clearly inside the small stack bounds
        val cam = 6.5f * density * size

        for (i in pages.indices) {
            val v = pages[i]
            v.visibility = View.VISIBLE
            v.rotation = 0f
            v.rotationX = 0f
            v.rotationY = 0f
            v.scaleX = 1f
            v.scaleY = 1f
            v.translationX = 0f
            v.translationY = 0f
            v.translationZ = 0f
            v.alpha = 1f
            v.pivotX = w / 2f
            v.pivotY = h / 2f
            v.cameraDistance = cam
            v.elevation = 0f

            // p: 0 = centered as current page
            //    -1 = one full page toward the "previous" direction
            //    +1 = one full page toward the "next" direction
            val pos = (i - currentPage) * size + offset
            val p = pos / size

            // Cull pages more than ~1 step away
            if (kotlin.math.abs(p) > 1.15f) {
                v.alpha = 0f
                if (swipeVertical) v.translationY = pos else v.translationX = pos
                continue
            }

            when (effect) {
                "none" -> {
                    if (swipeVertical) {
                        v.translationY = if (kotlin.math.abs(p) < 0.5f) 0f else pos
                    } else {
                        v.translationX = if (kotlin.math.abs(p) < 0.5f) 0f else pos
                    }
                    v.alpha = if (kotlin.math.abs(p) < 0.5f) 1f else 0f
                }

                // ── Cubo exterior / Cubo interior ────────────────────────────
                // Horizontal ya estaba bien. En vertical el signo de rotaciónX
                // quedaba invertido respecto al exterior/interior → se intercambian.
                "cube", "cube_in" -> {
                    val exterior = effect != "cube_in"
                    // Base: +1 exterior, -1 interior. En vertical hay que invertir
                    // porque el eje X tiene convención opuesta a Y en nuestra geometría.
                    var s = if (exterior) 1f else -1f
                    if (swipeVertical) s = -s

                    if (swipeVertical) {
                        if (p >= 0f) {
                            val edgeY = h * p
                            v.pivotY = 0f
                            v.translationY = edgeY
                            v.rotationX = s * 90f * p
                        } else {
                            val edgeY = h * (1f + p)
                            v.pivotY = h
                            v.translationY = edgeY - h
                            v.rotationX = s * 90f * p
                        }
                    } else {
                        if (p >= 0f) {
                            val edgeX = w * p
                            v.pivotX = 0f
                            v.translationX = edgeX
                            v.rotationY = s * 90f * p
                        } else {
                            val edgeX = w * (1f + p)
                            v.pivotX = w
                            v.translationX = edgeX - w
                            v.rotationY = s * 90f * p
                        }
                    }
                    val angle = if (swipeVertical) kotlin.math.abs(v.rotationX) else kotlin.math.abs(v.rotationY)
                    v.alpha = if (angle > 88f) 0f else 1f
                    // Cara más frontal (menor |ángulo|) queda delante
                    v.translationZ = (90f - angle) * density
                }

                // ── Bisagra: siempre mismo lado (izq / arriba) ────────────────
                // Vertical OK. Horizontal: corregir orden de capas (Z) para que
                // la página que debe ir detrás no tape a la otra.
                "hinge" -> {
                    if (swipeVertical) {
                        // Bisagra fija en borde SUPERIOR
                        v.pivotY = 0f
                        v.pivotX = w / 2f
                        // p>0 (swipe abajo, saliente): rotationX > 0
                        // p<0 (swipe arriba, saliente): rotationX < 0
                        v.rotationX = 90f * p
                        v.translationY = 0f
                        val angle = kotlin.math.abs(v.rotationX)
                        // Orden Z pedido:
                        //  · swipe ABAJO  → saliente ENCIMA de entrante
                        //  · swipe ARRIBA → saliente DETRÁS de entrante
                        // Swipe abajo:  saliente rotX>0, entrante rotX<0 → Z = +rotX
                        // Swipe arriba: saliente rotX<0, entrante rotX>0 → Z = +rotX
                        // (antes estaba con signo invertido: -rotX)
                        v.translationZ = v.rotationX * density
                        v.alpha = if (angle > 88f) 0f else 1f
                    } else {
                        // Bisagra fija en borde IZQUIERDO (sin cambios)
                        v.pivotX = 0f
                        v.pivotY = h / 2f
                        v.rotationY = 90f * p
                        v.translationX = 0f
                        val angle = kotlin.math.abs(v.rotationY)
                        v.translationZ = (-v.rotationY) * density
                        v.alpha = if (angle > 88f) 0f else 1f
                    }
                }

                // ── Dar la vuelta (hoja, eje según gesto) ─────────────────────
                // Horizontal (rotationY): ya perfecto.
                // Vertical (rotationX): invertir signos para que la parte cercana
                // al usuario quede del lado correcto según el swipe, y ordenar Z.
                "flip" -> {
                    if (p <= 0f) {
                        val progress = (-p).coerceIn(0f, 1f)
                        if (progress <= 0.5f) {
                            val angle = progress * 180f // 0 → 90
                            if (swipeVertical) {
                                // Eje horizontal: invertir respecto a la versión anterior
                                v.rotationX = angle // 0 → +90
                            } else {
                                v.rotationY = angle // 0 → +90 (OK)
                            }
                            v.alpha = 1f
                            // Primera mitad: esta página es la cercana
                            v.translationZ = 8f * density
                        } else {
                            v.alpha = 0f
                            if (swipeVertical) v.rotationX = 90f else v.rotationY = 90f
                            v.translationZ = 0f
                        }
                    } else {
                        val progress = (1f - p).coerceIn(0f, 1f)
                        if (progress >= 0.5f) {
                            val angle = progress * 180f - 180f // -90 → 0
                            if (swipeVertical) {
                                // Incoming starts at -90° (other side of the paper) → 0°
                                v.rotationX = angle // angle: -90 → 0
                            } else {
                                v.rotationY = angle // -90 → 0 (OK)
                            }
                            v.alpha = 1f
                            v.translationZ = 8f * density
                        } else {
                            v.alpha = 0f
                            if (swipeVertical) v.rotationX = -90f else v.rotationY = -90f
                            v.translationZ = 0f
                        }
                    }
                }

                // ── Dar la vuelta (invertido): eje perpendicular al gesto ─────
                "flip_vertical" -> {
                    if (p <= 0f) {
                        val progress = (-p).coerceIn(0f, 1f)
                        if (progress <= 0.5f) {
                            val angle = progress * 180f // 0 → 90
                            if (swipeVertical) {
                                // Gesto vertical → giro en Y (horizontal) — ya OK
                                v.rotationY = angle
                            } else {
                                // Gesto horizontal → giro en X (vertical) — corregir signo
                                v.rotationX = angle // era -angle
                            }
                            v.alpha = 1f
                            v.translationZ = 8f * density
                        } else {
                            v.alpha = 0f
                            if (swipeVertical) v.rotationY = 90f else v.rotationX = 90f
                            v.translationZ = 0f
                        }
                    } else {
                        val progress = (1f - p).coerceIn(0f, 1f)
                        if (progress >= 0.5f) {
                            val angle = progress * 180f - 180f // -90 → 0
                            if (swipeVertical) {
                                v.rotationY = angle
                            } else {
                                v.rotationX = angle
                            }
                            v.alpha = 1f
                            v.translationZ = 8f * density
                        } else {
                            v.alpha = 0f
                            if (swipeVertical) v.rotationY = -90f else v.rotationX = -90f
                            v.translationZ = 0f
                        }
                    }
                }

                "swing" -> {
                    v.pivotX = w / 2f
                    v.pivotY = h * 1.75f
                    val maxAngle = 90f
                    if (swipeVertical) {
                        v.rotation = maxAngle * p
                        v.translationY = pos * 0.25f
                    } else {
                        v.rotation = -maxAngle * p
                        v.translationX = pos * 0.25f
                    }
                    val ap = kotlin.math.abs(p)
                    v.alpha = when {
                        ap < 0.88f -> 1f
                        ap >= 1f -> 0f
                        else -> ((1f - ap) / 0.12f).coerceIn(0f, 1f)
                    }
                }

                "rotate" -> {
                    v.pivotX = w / 2f
                    v.pivotY = h * 2.4f
                    val maxAngle = 90f
                    if (swipeVertical) {
                        v.rotation = maxAngle * p
                    } else {
                        v.rotation = -maxAngle * p
                    }
                    val ap = kotlin.math.abs(p)
                    v.alpha = when {
                        ap < 0.88f -> 1f
                        ap >= 1f -> 0f
                        else -> ((1f - ap) / 0.12f).coerceIn(0f, 1f)
                    }
                }

                "accordion" -> {
                    if (swipeVertical) {
                        v.pivotY = if (p >= 0f) 0f else h
                        val sy = (1f - kotlin.math.abs(p)).coerceIn(0.02f, 1f)
                        v.scaleY = sy
                        v.translationY = 0f
                    } else {
                        v.pivotX = if (p >= 0f) 0f else w
                        val sx = (1f - kotlin.math.abs(p)).coerceIn(0.02f, 1f)
                        v.scaleX = sx
                        v.translationX = 0f
                    }
                    val ap = kotlin.math.abs(p)
                    v.alpha = when {
                        ap < 0.9f -> 1f
                        ap >= 1f -> 0f
                        else -> ((1f - ap) / 0.1f).coerceIn(0f, 1f)
                    }
                }

                "zoom_fade" -> {
                    if (swipeVertical) v.translationY = pos * 0.4f
                    else v.translationX = pos * 0.4f
                    val ap = kotlin.math.abs(p)
                    val s = (1f - ap * 0.4f).coerceIn(0.4f, 1f)
                    v.scaleX = s
                    v.scaleY = s
                    v.alpha = (1f - ap).coerceIn(0f, 1f)
                }

                // Misma idea que zoom_fade en escritorio + traslación (la pila ya
                // traslada en zoom_fade; aquí reforzamos un poco el desplazamiento).
                "zoom_fade_slide" -> {
                    if (swipeVertical) v.translationY = pos * 0.55f
                    else v.translationX = pos * 0.55f
                    val ap = kotlin.math.abs(p)
                    val s = (1f - ap * 0.35f).coerceIn(0.4f, 1f)
                    v.scaleX = s
                    v.scaleY = s
                    v.alpha = (1f - ap).coerceIn(0f, 1f)
                }

                "crystal" -> {
                    if (swipeVertical) v.translationY = pos
                    else v.translationX = pos
                    val ap = kotlin.math.abs(p)
                    val s = (1f - ap * 0.12f).coerceIn(0.8f, 1f)
                    v.scaleX = s
                    v.scaleY = s
                    v.alpha = (1f - ap).coerceIn(0f, 1f)
                }

                else -> {
                    // simple
                    if (swipeVertical) v.translationY = pos
                    else v.translationX = pos
                    val ap = kotlin.math.abs(p)
                    v.alpha = (1f - ap * 0.5f).coerceIn(0.25f, 1f)
                }
            }
        }
        invalidate()
    }

    private fun animateToPage(target: Int) {
        if (pages.isEmpty()) return
        val n = pages.size
        val dest = ((target % n) + n) % n
        if (dest == currentPage && settled) return

        pageAnimator?.cancel()
        settled = false
        val size = if (swipeVertical) height.coerceAtLeast(1) else width.coerceAtLeast(1)
        // Compute how far we need to travel from current dragOffset
        // We treat dest as relative step from currentPage
        var delta = dest - currentPage
        if (delta > n / 2) delta -= n
        if (delta < -n / 2) delta += n
        val targetOffset = -delta * size.toFloat()
        val startOffset = dragOffset

        pageAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                dragOffset = startOffset + (targetOffset - startOffset) * t
                applyDragOffset(dragOffset)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    currentPage = dest
                    dragOffset = 0f
                    settleImmediate()
                    onPageChanged?.invoke(currentPage)
                }
            })
            start()
        }
    }

    // ── Touch ───────────────────────────────────────────────────────────────

    @SuppressLint("ClickableViewAccessibility")
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (pagingLocked) return false
        if (pages.size <= 1) return false // let empty / single page pass through to host / +
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastX = ev.x
                lastY = ev.y
                tracking = false
                pageAnimator?.cancel()
                // Do NOT requestDisallow on DOWN — parent wrap must still see MOVE
                // to cancel its long-press arm when the user is just swiping pages.
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                val adx = abs(dx)
                val ady = abs(dy)
                if (!tracking) {
                    // Any clear movement cancels parent long-press via onPagingStarted
                    if (adx > touchSlop * 0.55f || ady > touchSlop * 0.55f) {
                        onPagingStarted?.invoke()
                    }
                    if (swipeVertical) {
                        if (ady > touchSlop * 0.7f && ady >= adx) {
                            tracking = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                            return true
                        }
                    } else {
                        if (adx > touchSlop * 0.7f && adx >= ady) {
                            tracking = true
                            parent?.requestDisallowInterceptTouchEvent(true)
                            return true
                        }
                    }
                }
                return tracking
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracking = false
                parent?.requestDisallowInterceptTouchEvent(false)
                onPagingEnded?.invoke()
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (pagingLocked) return false
        if (pages.size <= 1) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastX = ev.x
                lastY = ev.y
                tracking = false
                settled = false
                pageAnimator?.cancel()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx0 = ev.x - downX
                val dy0 = ev.y - downY
                if (!tracking) {
                    val adx = abs(dx0)
                    val ady = abs(dy0)
                    if (adx > touchSlop * 0.55f || ady > touchSlop * 0.55f) {
                        onPagingStarted?.invoke()
                    }
                    val start = if (swipeVertical) {
                        ady > touchSlop * 0.7f && ady >= adx
                    } else {
                        adx > touchSlop * 0.7f && adx >= ady
                    }
                    if (!start) return true
                    tracking = true
                    settled = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                val dx = ev.x - lastX
                val dy = ev.y - lastY
                lastX = ev.x
                lastY = ev.y
                if (swipeVertical) {
                    dragOffset += dy
                } else {
                    dragOffset += dx
                }
                // Rubber-band slightly at ends (we still allow infinite loop, so mild)
                applyDragOffset(dragOffset)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!tracking) return false
                tracking = false
                parent?.requestDisallowInterceptTouchEvent(false)
                onPagingEnded?.invoke()
                val size = if (swipeVertical) height.coerceAtLeast(1) else width.coerceAtLeast(1)
                val threshold = size * 0.22f
                val velocityHint = dragOffset // simple: use displacement as proxy
                val step = when {
                    velocityHint < -threshold -> 1
                    velocityHint > threshold -> -1
                    else -> 0
                }
                if (step != 0) {
                    animateToPage(currentPage + step)
                } else {
                    // snap back
                    pageAnimator?.cancel()
                    pageAnimator = ValueAnimator.ofFloat(dragOffset, 0f).apply {
                        duration = 180L
                        interpolator = DecelerateInterpolator()
                        addUpdateListener { anim ->
                            dragOffset = anim.animatedValue as Float
                            applyDragOffset(dragOffset)
                        }
                        addListener(object : android.animation.AnimatorListenerAdapter() {
                            override fun onAnimationEnd(animation: android.animation.Animator) {
                                settleImmediate()
                            }
                        })
                        start()
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}
