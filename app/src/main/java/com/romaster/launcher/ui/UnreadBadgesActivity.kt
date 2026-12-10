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

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.romaster.launcher.R
import com.romaster.launcher.data.LauncherPrefs
import kotlin.math.roundToInt

/**
 * Nova-inspired "Distintivos de no leídos" settings with live preview.
 */
class UnreadBadgesActivity : AppCompatActivity() {

    private lateinit var prefs: LauncherPrefs
    private lateinit var rootList: LinearLayout
    private var previewHost: FrameLayout? = null
    private var previewBadge: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = LauncherPrefs(this)
        supportActionBar?.hide()

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0D1B2A.toInt())
            setPadding(0, dp(8), 0, 0)
        }
        // Custom top bar: back arrow + bold title (NoActionBar theme)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(16), dp(10))
        }
        bar.addView(TextView(this).apply {
            text = "◀"
            textSize = 22f
            setTextColor(0xFF00E5FF.toInt())
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
            contentDescription = "Volver"
        })
        bar.addView(TextView(this).apply {
            text = "Distintivos de no leídos"
            textSize = 20f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bar.addView(Switch(this).apply {
            isChecked = prefs.badgesEnabled
            setOnCheckedChangeListener { _, on ->
                prefs.badgesEnabled = on
                if (on && !isNotificationAccessEnabled()) {
                    Toast.makeText(this@UnreadBadgesActivity, "Activá el acceso a notificaciones", Toast.LENGTH_LONG).show()
                    openNotificationAccessSettings()
                }
                rebuild()
            }
        })
        outer.addView(bar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        rootList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        scroll.addView(rootList)
        outer.addView(scroll)
        setContentView(outer)
        rebuild()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish(); return true
    }

    private fun rebuild() {
        rootList.removeAllViews()
        previewHost = null
        previewBadge = null

        if (!prefs.badgesEnabled) {
            addHint("Activá el interruptor de arriba para configurar estilo, tamaño y posición del distintivo.")
            return
        }

        // Style
        addLabel("Elegir un estilo")
        val styleGroup = RadioGroup(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(8))
        }
        val idDots = View.generateViewId()
        val idNum = View.generateViewId()
        styleGroup.addView(RadioButton(this).apply {
            id = idDots
            text = "  "
            isChecked = prefs.badgeStyle == "dots"
        })
        styleGroup.addView(makeStyleChip(dots = true))
        styleGroup.addView(TextView(this).apply {
            text = "   "
        })
        styleGroup.addView(RadioButton(this).apply {
            id = idNum
            text = "  "
            isChecked = prefs.badgeStyle != "dots"
        })
        styleGroup.addView(makeStyleChip(dots = false))
        styleGroup.setOnCheckedChangeListener { _, checkedId ->
            prefs.badgeStyle = if (checkedId == idDots) "dots" else "numeric"
            refreshPreviewBadge()
        }
        rootList.addView(styleGroup)

        // Size — proper RadioGroup so only one stays selected
        addLabel("Tamaño")
        val sizeGroup = RadioGroup(this).apply { orientation = LinearLayout.VERTICAL }
        val sizeIds = mapOf(
            "large" to View.generateViewId(),
            "medium" to View.generateViewId(),
            "small" to View.generateViewId()
        )
        listOf("large" to "Grande", "medium" to "Mediano", "small" to "Pequeño").forEach { (key, label) ->
            sizeGroup.addView(RadioButton(this).apply {
                id = sizeIds[key]!!
                text = label
                setTextColor(0xFFFFFFFF.toInt())
                isChecked = prefs.badgeSize == key
            })
        }
        sizeGroup.setOnCheckedChangeListener { _, checkedId ->
            val key = sizeIds.entries.firstOrNull { it.value == checkedId }?.key ?: return@setOnCheckedChangeListener
            prefs.badgeSize = key
            refreshPreviewBadge()
        }
        rootList.addView(sizeGroup)

        // Live position + curvature preview with custom icon
        addLabel("Posición")
        rootList.addView(makeLivePreview())

        addButton(
            if (isNotificationAccessEnabled()) "Acceso a notificaciones: concedido"
            else "Conceder acceso a notificaciones"
        ) { openNotificationAccessSettings() }

        addLabel("Curvatura de esquina")
        rootList.addView(SeekBar(this).apply {
            max = 50
            progress = prefs.badgeCornerRadius
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    prefs.badgeCornerRadius = progress
                    refreshPreviewBadge()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        })

        rootList.addView(CheckBox(this).apply {
            text = "Contorno"
            setTextColor(0xFFFFFFFF.toInt())
            isChecked = prefs.badgeStroke
            setOnCheckedChangeListener { _, c ->
                prefs.badgeStroke = c
                refreshPreviewBadge()
            }
        })

        // Colors (Nova-style)
        addLabel("Colores")
        addColorRow("Relleno del distintivo", prefs.badgeColor) {
            prefs.badgeColor = it
            refreshPreviewBadge()
            rebuild()
        }
        addColorRow("Texto del contador", prefs.badgeTextColor) {
            prefs.badgeTextColor = it
            refreshPreviewBadge()
            rebuild()
        }
        addColorRow("Contorno", prefs.badgeStrokeColor) {
            prefs.badgeStrokeColor = it
            refreshPreviewBadge()
            rebuild()
        }

        addHint("Los distintivos se actualizan al recibir o descartar notificaciones. Requiere acceso al servicio de notificaciones del sistema.")
    }

    private fun makeStyleChip(dots: Boolean): TextView {
        val density = resources.displayMetrics.density
        return TextView(this).apply {
            text = if (dots) " " else "3"
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(prefs.badgeTextColor)
            val s = (28 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(s, s).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = s * (prefs.badgeCornerRadius / 100f)
                setColor(prefs.badgeColor)
                if (prefs.badgeStroke) {
                    setStroke((1.5f * density).toInt(), prefs.badgeStrokeColor)
                }
            }
        }
    }

    private fun makeLivePreview(): FrameLayout {
        val density = resources.displayMetrics.density
        val box = (140 * density).toInt()
        val frame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(box, box).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                setColor(0xFF1B2838.toInt())
                cornerRadius = 16f * density
            }
        }
        previewHost = frame

        // Custom icon centered
        val iconSize = (64 * density).toInt()
        frame.addView(ImageView(this).apply {
            try {
                setImageResource(R.drawable.ic_unread_indicators)
            } catch (_: Exception) {
                setImageResource(android.R.drawable.ic_dialog_email)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER)
        })

        // Corner radio buttons
        val positions = listOf(
            Gravity.TOP or Gravity.START,
            Gravity.TOP or Gravity.END,
            Gravity.BOTTOM or Gravity.START,
            Gravity.BOTTOM or Gravity.END
        )
        val rbIds = IntArray(4) { View.generateViewId() }
        positions.forEachIndexed { idx, g ->
            frame.addView(RadioButton(this).apply {
                id = rbIds[idx]
                isChecked = prefs.badgePosition == idx
                setOnClickListener {
                    prefs.badgePosition = idx
                    // Clear siblings
                    for (i in 0 until 4) {
                        if (i != idx) {
                            (frame.findViewById<RadioButton>(rbIds[i]))?.isChecked = false
                        }
                    }
                    isChecked = true
                    refreshPreviewBadge()
                }
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    g
                )
            })
        }

        // Floating badge preview (positioned over icon, Nova-like overhang)
        val badge = TextView(this).apply {
            gravity = Gravity.CENTER
            elevation = 6f * density
        }
        previewBadge = badge
        frame.addView(badge)
        refreshPreviewBadge()
        return frame
    }

    private fun refreshPreviewBadge() {
        val badge = previewBadge ?: return
        val host = previewHost ?: return
        val density = resources.displayMetrics.density
        val sizeFrac = when (prefs.badgeSize) {
            "large" -> 0.42f
            "medium" -> 0.34f
            else -> 0.28f
        }
        // Icon is ~64dp centered in 140dp box
        val iconPx = (64 * density)
        val badgeD = (iconPx * sizeFrac).roundToInt().coerceAtLeast((14 * density).toInt())
        val box = host.layoutParams?.width ?: (140 * density).toInt()
        val iconLeft = (box - iconPx) / 2f
        val iconTop = (box - iconPx) / 2f
        val overhang = badgeD * 0.32f
        val left: Float
        val top: Float
        when (prefs.badgePosition) {
            0 -> { left = iconLeft - overhang * 0.25f; top = iconTop - overhang * 0.25f }
            2 -> { left = iconLeft - overhang * 0.25f; top = iconTop + iconPx - badgeD + overhang * 0.25f }
            3 -> { left = iconLeft + iconPx - badgeD + overhang * 0.25f; top = iconTop + iconPx - badgeD + overhang * 0.25f }
            else -> { left = iconLeft + iconPx - badgeD + overhang * 0.25f; top = iconTop - overhang * 0.25f }
        }
        badge.text = if (prefs.badgeStyle == "dots") " " else "3"
        badge.setTextColor(prefs.badgeTextColor)
        badge.textSize = (badgeD * (if (prefs.badgeStyle == "dots") 0.2f else 0.38f) / density)
        badge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = badgeD * (prefs.badgeCornerRadius / 100f)
            setColor(prefs.badgeColor)
            if (prefs.badgeStroke) {
                setStroke((1.5f * density).toInt().coerceAtLeast(1), prefs.badgeStrokeColor)
            }
        }
        val lp = FrameLayout.LayoutParams(badgeD, badgeD)
        lp.leftMargin = left.roundToInt()
        lp.topMargin = top.roundToInt()
        badge.layoutParams = lp
        badge.requestLayout()
        host.invalidate()
    }

    private fun addColorRow(title: String, color: Int, onPick: (Int) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { showColorPicker(title, color, onPick) }
        }
        row.addView(TextView(this).apply {
            text = title
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(TextView(this).apply {
            text = String.format("#%06X", color and 0xFFFFFF)
            setTextColor(0xFF90A4AE.toInt())
            textSize = 12f
            setPadding(0, 0, dp(10), 0)
        })
        row.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(dp(1), 0x66FFFFFF)
            }
        })
        rootList.addView(row)
    }

    private fun showColorPicker(title: String, initial: Int, onPick: (Int) -> Unit) {
        val density = resources.displayMetrics.density
        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        val preview = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = 8f * density
                setColor(Color.HSVToColor(hsv))
            }
        }
        panel.addView(preview)

        fun refreshPreview() {
            val c = Color.HSVToColor(hsv)
            (preview.background as GradientDrawable).setColor(c)
        }

        fun addSlider(label: String, max: Int, value: Int, onChange: (Int) -> Unit) {
            panel.addView(TextView(this).apply {
                text = label
                setTextColor(0xFFB0BEC5.toInt())
                textSize = 13f
            })
            panel.addView(SeekBar(this).apply {
                this.max = max
                progress = value
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            onChange(progress)
                            refreshPreview()
                        }
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            })
        }

        addSlider("Hue ${hsv[0].roundToInt()}°", 360, hsv[0].roundToInt()) {
            hsv[0] = it.toFloat()
        }
        addSlider("Saturation ${(hsv[1] * 100).roundToInt()}%", 100, (hsv[1] * 100).roundToInt()) {
            hsv[1] = it / 100f
        }
        addSlider("Brightness ${(hsv[2] * 100).roundToInt()}%", 100, (hsv[2] * 100).roundToInt()) {
            hsv[2] = it / 100f
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(panel)
            .setPositiveButton("Aplicar") { d, _ ->
                onPick(Color.HSVToColor(hsv) or 0xFF000000.toInt())
                d.dismiss()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun addSwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }
        row.addView(TextView(this).apply {
            text = title
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, c -> onChange(c) }
        })
        rootList.addView(row)
    }

    private fun addLabel(t: String) {
        rootList.addView(TextView(this).apply {
            text = t
            setTextColor(0xFFB0BEC5.toInt())
            textSize = 13f
            setPadding(0, dp(16), 0, dp(6))
        })
    }

    private fun addHint(t: String) {
        rootList.addView(TextView(this).apply {
            text = t
            setTextColor(0xFF90A4AE.toInt())
            textSize = 13f
            setPadding(0, dp(8), 0, dp(8))
        })
    }

    private fun addButton(label: String, onClick: () -> Unit) {
        rootList.addView(Button(this).apply {
            text = label
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        })
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val cn = ComponentName(this, RomasterNotificationListener::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(':').any {
            val c = ComponentName.unflattenFromString(it) ?: return@any false
            c.packageName == packageName && c.className == cn.className
        }
    }

    private fun openNotificationAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo abrir Ajustes", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()
}
