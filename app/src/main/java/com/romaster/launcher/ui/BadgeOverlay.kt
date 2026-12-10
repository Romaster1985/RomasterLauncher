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

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.romaster.launcher.data.LauncherPrefs
import kotlin.math.roundToInt

/**
 * Builds a FrameLayout that holds an icon and a separate badge overlay that sits
 * outside the icon bounds (Nova-style). The frame is slightly larger than the icon
 * so the badge is not clipped.
 */
object BadgeOverlay {

    /** Extra space around the icon so the badge can overhang without clipping. */
    fun frameSize(iconSize: Int, prefs: LauncherPrefs, hasBadge: Boolean): Int {
        if (!hasBadge || !prefs.badgesEnabled) return iconSize
        val badgeD = badgeDiameter(iconSize, prefs)
        val pad = (badgeD * 0.55f).roundToInt().coerceAtLeast(4)
        return iconSize + pad
    }

    fun badgeDiameter(iconSize: Int, prefs: LauncherPrefs): Int {
        val sizeFrac = when (prefs.badgeSize) {
            "large" -> 0.42f
            "medium" -> 0.34f
            else -> 0.28f
        }
        return (iconSize * sizeFrac).roundToInt().coerceAtLeast(12)
    }

    /**
     * Attach or update a badge TextView inside [frame]. Frame should be sized with
     * [frameSize] and have clipChildren=false.
     */
    fun apply(frame: FrameLayout, count: Int, iconSize: Int, prefs: LauncherPrefs) {
        val existing = frame.findViewWithTag<View>("badge_overlay")
        existing?.let { frame.removeView(it) }

        if (count <= 0 || !prefs.badgesEnabled) return

        val density = frame.resources.displayMetrics.density
        val badgeD = badgeDiameter(iconSize, prefs)
        val label = when {
            prefs.badgeStyle == "dots" -> " "
            count > 99 -> "99+"
            else -> count.toString()
        }
        val badge = TextView(frame.context).apply {
            tag = "badge_overlay"
            gravity = Gravity.CENTER
            text = label
            setTextColor(prefs.badgeTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, badgeD * (if (label.length > 2) 0.38f else 0.48f))
            elevation = 8f * density
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = badgeD * (prefs.badgeCornerRadius / 100f)
                setColor(prefs.badgeColor)
                if (prefs.badgeStroke) {
                    setStroke((1.5f * density).toInt().coerceAtLeast(1), prefs.badgeStrokeColor)
                }
            }
        }

        val gravity = when (prefs.badgePosition) {
            0 -> Gravity.TOP or Gravity.START
            2 -> Gravity.BOTTOM or Gravity.START
            3 -> Gravity.BOTTOM or Gravity.END
            else -> Gravity.TOP or Gravity.END
        }
        val frameSz = frameSize(iconSize, prefs, true)
        val iconOffset = (frameSz - iconSize) / 2f
        val overhang = badgeD * 0.28f

        val lp = FrameLayout.LayoutParams(badgeD, badgeD, gravity)
        when (prefs.badgePosition) {
            0 -> {
                lp.leftMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
                lp.topMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
            }
            2 -> {
                lp.leftMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
                lp.bottomMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
            }
            3 -> {
                lp.rightMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
                lp.bottomMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
            }
            else -> {
                lp.rightMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
                lp.topMargin = (iconOffset - overhang).roundToInt().coerceAtLeast(0)
            }
        }
        frame.addView(badge, lp)
        badge.bringToFront()
    }

    /** Full icon + optional badge frame for desktop / dock / folder cells. */
    fun buildFrame(
        context: Context,
        iconDrawable: Drawable?,
        iconSize: Int,
        count: Int,
        prefs: LauncherPrefs
    ): FrameLayout {
        val hasBadge = count > 0 && prefs.badgesEnabled
        val frameSz = frameSize(iconSize, prefs, hasBadge)
        val frame = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(frameSz, frameSz)
            clipChildren = false
            clipToPadding = false
        }
        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(iconDrawable)
            elevation = 2f * context.resources.displayMetrics.density
            tag = "icon_image"
        }
        frame.addView(image)
        apply(frame, count, iconSize, prefs)
        return frame
    }
}
