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

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import com.romaster.launcher.data.LauncherPrefs
import kotlin.math.max

/**
 * Wraps an app icon [Drawable] and paints an unread badge according to [LauncherPrefs].
 * Badge sits slightly outside the icon corner (Nova-like overhang).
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

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        // Inset the base icon a little so the badge can overhang without being clipped
        // as hard against the view edge.
        val inset = if (count > 0 && prefs.badgesEnabled) {
            (max(bounds.width(), bounds.height()) * 0.06f).toInt().coerceAtLeast(1)
        } else 0
        base.setBounds(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset
        )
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
        // Push outward past the icon edge (Nova-style)
        val overhang = badgeD * 0.32f
        val left: Float
        val top: Float
        when (prefs.badgePosition) {
            0 -> { // top-left
                left = b.left - overhang * 0.25f
                top = b.top - overhang * 0.25f
            }
            2 -> { // bottom-left
                left = b.left - overhang * 0.25f
                top = b.bottom - badgeD + overhang * 0.25f
            }
            3 -> { // bottom-right
                left = b.right - badgeD + overhang * 0.25f
                top = b.bottom - badgeD + overhang * 0.25f
            }
            else -> { // top-right (default)
                left = b.right - badgeD + overhang * 0.25f
                top = b.top - overhang * 0.25f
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
