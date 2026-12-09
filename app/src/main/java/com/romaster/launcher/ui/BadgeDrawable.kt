package com.romaster.launcher.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import com.romaster.launcher.data.LauncherPrefs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Wraps an app icon [Drawable] and paints an unread badge according to [LauncherPrefs].
 */
class BadgeDrawable(
    private val base: Drawable,
    private val count: Int,
    private val prefs: LauncherPrefs
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = prefs.badgeTextColor
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFFFFFFF.toInt()
    }

    init {
        base.bounds = bounds
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        base.bounds = bounds
    }

    override fun draw(canvas: Canvas) {
        base.draw(canvas)
        if (count <= 0 || !prefs.badgesEnabled) return
        val b = bounds
        if (b.isEmpty) return
        val sizeFrac = when (prefs.badgeSize) {
            "large" -> 0.42f
            "medium" -> 0.34f
            else -> 0.28f
        }
        val badgeD = max(b.width(), b.height()) * sizeFrac
        val margin = badgeD * 0.08f
        val left: Float
        val top: Float
        when (prefs.badgePosition) {
            0 -> { // top-left
                left = b.left + margin
                top = b.top + margin
            }
            2 -> { // bottom-left
                left = b.left + margin
                top = b.bottom - badgeD - margin
            }
            3 -> { // bottom-right
                left = b.right - badgeD - margin
                top = b.bottom - badgeD - margin
            }
            else -> { // top-right (default)
                left = b.right - badgeD - margin
                top = b.top + margin
            }
        }
        val rect = RectF(left, top, left + badgeD, top + badgeD)
        val radius = badgeD * (prefs.badgeCornerRadius / 100f).coerceIn(0f, 0.5f)
        paint.style = Paint.Style.FILL
        paint.color = prefs.badgeColor
        canvas.drawRoundRect(rect, radius, radius, paint)
        if (prefs.badgeStroke) {
            strokePaint.color = prefs.badgeStrokeColor
            strokePaint.strokeWidth = max(1f, badgeD * 0.06f)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        if (prefs.badgeStyle != "dots") {
            val label = if (count > 99) "99+" else count.toString()
            textPaint.textSize = badgeD * (if (label.length > 2) 0.42f else 0.55f)
            textPaint.color = prefs.badgeTextColor
            val cx = rect.centerX()
            val cy = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(label, cx, cy, textPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        base.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        base.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = base.intrinsicWidth
    override fun getIntrinsicHeight(): Int = base.intrinsicHeight
}
