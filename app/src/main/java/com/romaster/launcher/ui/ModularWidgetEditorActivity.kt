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

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.romaster.launcher.formula.FormulaEngine
import java.io.File
import java.io.FileOutputStream

/**
 * Editor for the modular formula widget (KWGT/KLWP-style `$df(...)`).
 * Top bar + live preview are pinned; only the control panel scrolls.
 */
class ModularWidgetEditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_FORMULA = "formula"
        const val EXTRA_FONT_PATH = "font_path"
        const val EXTRA_COLOR1 = "color1"
        const val EXTRA_COLOR2 = "color2"
        const val EXTRA_GRADIENT = "gradient"
        const val EXTRA_TEXT_SIZE = "text_size_sp"
        const val EXTRA_BLEND = "blend_strength"
        const val EXTRA_BLEND_CENTER = "blend_center"
        const val EXTRA_GRAD_VERTICAL = "grad_vertical"
        const val EXTRA_ALIGN = "align"
        /** On-screen pixel size of the widget on the home desktop (for 1:1 preview). */
        const val EXTRA_WIDGET_W = "widget_w"
        const val EXTRA_WIDGET_H = "widget_h"
        const val RESULT_FORMULA = "formula"
        const val RESULT_FONT_PATH = "font_path"
        const val RESULT_COLOR1 = "color1"
        const val RESULT_COLOR2 = "color2"
        const val RESULT_GRADIENT = "gradient"
        const val RESULT_TEXT_SIZE = "text_size_sp"
        const val RESULT_BLEND = "blend_strength"
        const val RESULT_BLEND_CENTER = "blend_center"
        const val RESULT_GRAD_VERTICAL = "grad_vertical"
        const val RESULT_ALIGN = "align"
        private const val REQ_FONT = 4401
        private const val SIZE_MIN = 8
        private const val SIZE_MAX = 200
    }

    private lateinit var preview: TextView
    private lateinit var previewCard: FrameLayout
    private lateinit var previewHost: FrameLayout
    private lateinit var formulaEdit: EditText
    private lateinit var fontBtn: TextView
    private lateinit var sizeValueLabel: TextView
    private lateinit var blendValueLabel: TextView
    private lateinit var centerValueLabel: TextView
    private var formula: String = "\$df(hh:mm)\$"
    private var fontPath: String = ""
    private var color1: Int = 0xFFFFFFFF.toInt()
    private var color2: Int = 0xFF00E5FF.toInt()
    private var gradient: Boolean = false
    private var textSizeSp: Float = 28f
    private var blendStrength: Float = 1f
    private var blendCenter: Float = 0.5f
    private var gradientVertical: Boolean = true
    private var align: Int = Gravity.CENTER
    /** Real on-screen widget size in px (from HomeActivity). */
    private var widgetW: Int = 0
    private var widgetH: Int = 0
    /** Visual scale applied to the 1:1 preview card so it fits the editor. */
    private var previewScale: Float = 1f
    private val handler = Handler(Looper.getMainLooper())
    /** Throttle slider-driven preview updates to ~60fps instead of every motion event. */
    private val throttledRefresh = Runnable { refreshPreview(full = true) }
    private var lastPreviewText = ""
    private var cachedShaderKey = ""
    private var cachedAlign = Int.MIN_VALUE
    private var cachedSizeSp = Float.NaN
    private var evaluating = false
    private val evalExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val tick = object : Runnable {
        override fun run() {
            // Light tick: only re-evaluate formula text (clock digits etc.)
            refreshPreview(full = false)
            handler.postDelayed(this, 1000L)
        }
    }

    /** Schedule a full preview refresh, coalescing rapid SeekBar events. */
    private fun schedulePreviewRefresh() {
        handler.removeCallbacks(throttledRefresh)
        handler.postDelayed(throttledRefresh, 16L)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        formula = intent.getStringExtra(EXTRA_FORMULA) ?: formula
        fontPath = intent.getStringExtra(EXTRA_FONT_PATH) ?: ""
        color1 = intent.getIntExtra(EXTRA_COLOR1, color1)
        color2 = intent.getIntExtra(EXTRA_COLOR2, color2)
        gradient = intent.getBooleanExtra(EXTRA_GRADIENT, false)
        textSizeSp = intent.getFloatExtra(EXTRA_TEXT_SIZE, textSizeSp)
            .coerceIn(SIZE_MIN.toFloat(), SIZE_MAX.toFloat())
        blendStrength = intent.getFloatExtra(EXTRA_BLEND, 1f).coerceIn(0f, 1f)
        blendCenter = intent.getFloatExtra(EXTRA_BLEND_CENTER, 0.5f).coerceIn(0f, 1f)
        gradientVertical = intent.getBooleanExtra(EXTRA_GRAD_VERTICAL, true)
        align = intent.getIntExtra(EXTRA_ALIGN, Gravity.CENTER)
        widgetW = intent.getIntExtra(EXTRA_WIDGET_W, 0)
        widgetH = intent.getIntExtra(EXTRA_WIDGET_H, 0)

        val density = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1565C0.toInt())
            setPadding(0, dp(8), 0, 0)
        }

        // ── Sticky top bar ──
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(12), dp(8))
        }
        bar.addView(TextView(this).apply {
            text = "Editor de módulo"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bar.addView(TextView(this).apply {
            text = "Guardar"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = 20f * density
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
                colors = intArrayOf(0xFF00E5FF.toInt(), 0xFFE040FB.toInt())
            }
            setOnClickListener { saveAndFinish() }
        })
        root.addView(bar)

        // ── Sticky live preview sized like the real widget (1:1 px, scaled to fit) ──
        // Available box: full width minus side margins, up to ~38% of screen height
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val sidePad = dp(16)
        val maxPreviewW = (screenW - sidePad * 2).coerceAtLeast(dp(120))
        val maxPreviewH = (screenH * 0.38f).toInt().coerceAtLeast(dp(80))
        // Fallback size if caller didn't pass dimensions (e.g. old intent): 5×2-ish
        val srcW = if (widgetW > 0) widgetW else (maxPreviewW)
        val srcH = if (widgetH > 0) widgetH else dp(120)
        previewScale = minOf(
            1f,
            maxPreviewW.toFloat() / srcW.toFloat(),
            maxPreviewH.toFloat() / srcH.toFloat()
        )
        val displayW = (srcW * previewScale).toInt().coerceAtLeast(1)
        val displayH = (srcH * previewScale).toInt().coerceAtLeast(1)

        // Host reserves the *scaled* layout space; card is 1:1 widget pixels then scaleX/Y
        previewHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(displayW, displayH).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(10)
            }
            clipChildren = true
            clipToPadding = true
        }
        previewCard = FrameLayout(this).apply {
            // Exact widget pixel size — coordinate space matches the desktop module
            layoutParams = FrameLayout.LayoutParams(srcW, srcH)
            background = GradientDrawable().apply {
                cornerRadius = 16f * density
                setColor(0xFF000000.toInt())
            }
            clipChildren = true
            clipToPadding = true
            // Same padding as createModularWidgetView host
            setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
            pivotX = 0f
            pivotY = 0f
            scaleX = previewScale
            scaleY = previewScale
        }
        preview = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextColor(color1)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            includeFontPadding = false
            maxLines = 12
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                align
            )
        }
        previewCard.addView(preview)
        previewHost.addView(previewCard)
        root.addView(previewHost)

        // ── Scrollable controls only ──
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(24))
        }
        scroll.addView(content)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = 18f * density
                setColor(0xFFECEFF1.toInt())
            }
        }

        card.addView(label("Fórmula:"))
        formulaEdit = EditText(this).apply {
            setText(formula)
            setTextColor(0xFF212121.toInt())
            setHintTextColor(0xFF9E9E9E.toInt())
            setBackgroundColor(0xFFFFFFFF.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10))
            minLines = 2
            maxLines = 6
            textSize = 14f
            setOnFocusChangeListener { _, _ -> schedulePreviewRefresh() }
        }
        formulaEdit.addTextChangedListener(SimpleTextWatcher { schedulePreviewRefresh() })
        card.addView(formulaEdit)

        card.addView(label("Fuente:"))
        fontBtn = TextView(this).apply {
            text = fontLabel()
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = 22f * density
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
                colors = intArrayOf(0xFF0277BD.toInt(), 0xFF01579B.toInt())
            }
            setOnClickListener { pickFont() }
        }
        card.addView(fontBtn)

        card.addView(label("Tamaño de texto:"))
        sizeValueLabel = TextView(this).apply {
            text = "${textSizeSp.toInt()} sp"
            setTextColor(0xFF455A64.toInt())
            textSize = 12f
            gravity = Gravity.END
        }
        card.addView(sizeValueLabel)
        card.addView(SeekBar(this).apply {
            max = SIZE_MAX - SIZE_MIN
            progress = (textSizeSp.toInt() - SIZE_MIN).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    textSizeSp = (SIZE_MIN + progress).toFloat()
                    sizeValueLabel.text = "${textSizeSp.toInt()} sp"
                    schedulePreviewRefresh()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        })

        card.addView(label("Alineación:"))
        card.addView(buildAlignGrid())

        card.addView(label("Colores:"))
        val modeGroup = RadioGroup(this).apply { orientation = LinearLayout.HORIZONTAL }
        val rbSimple = RadioButton(this).apply {
            text = "Simple"
            setTextColor(0xFF212121.toInt())
            id = View.generateViewId()
        }
        val rbGrad = RadioButton(this).apply {
            text = "Fundido"
            setTextColor(0xFF212121.toInt())
            id = View.generateViewId()
        }
        modeGroup.addView(rbSimple)
        modeGroup.addView(rbGrad)
        modeGroup.check(if (gradient) rbGrad.id else rbSimple.id)
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            gradient = checkedId == rbGrad.id
            // Apply solid/gradient switch immediately (don't wait for async formula eval)
            if (!gradient) {
                preview.paint.shader = null
                cachedShaderKey = "solid"
                preview.setTextColor(color1)
                preview.invalidate()
            } else {
                cachedShaderKey = ""
                preview.post { applyGradientIfNeeded() }
            }
            schedulePreviewRefresh()
            rebuildColorRow(card)
            updateGradientExtrasVisibility(card)
        }
        card.addView(modeGroup)

        card.addView(LinearLayout(this).apply {
            tag = "color_row"
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        })
        rebuildColorRow(card)

        card.addView(TextView(this).apply {
            tag = "grad_orient_label"
            text = "Orientación de fundido:"
            setTextColor(0xFF455A64.toInt())
            textSize = 13f
            setPadding(0, dp(10), 0, dp(4))
        })
        val orientGroup = RadioGroup(this).apply {
            tag = "grad_orient_group"
            orientation = LinearLayout.HORIZONTAL
        }
        val rbH = RadioButton(this).apply {
            text = "Horizontal"
            setTextColor(0xFF212121.toInt())
            id = View.generateViewId()
        }
        val rbV = RadioButton(this).apply {
            text = "Vertical"
            setTextColor(0xFF212121.toInt())
            id = View.generateViewId()
        }
        orientGroup.addView(rbH)
        orientGroup.addView(rbV)
        orientGroup.check(if (gradientVertical) rbV.id else rbH.id)
        orientGroup.setOnCheckedChangeListener { _, checkedId ->
            gradientVertical = checkedId == rbV.id
            refreshPreview()
        }
        card.addView(orientGroup)

        // Blend strength
        card.addView(TextView(this).apply {
            tag = "blend_label"
            text = "Fuerza de Fundido:"
            setTextColor(0xFF455A64.toInt())
            textSize = 13f
            setPadding(0, dp(10), 0, dp(4))
        })
        blendValueLabel = TextView(this).apply {
            tag = "blend_value"
            text = "${(blendStrength * 100).toInt()} %"
            setTextColor(0xFF455A64.toInt())
            textSize = 12f
            gravity = Gravity.END
        }
        card.addView(blendValueLabel)
        card.addView(SeekBar(this).apply {
            tag = "blend_seek"
            max = 100
            progress = (blendStrength * 100).toInt().coerceIn(0, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    blendStrength = progress / 100f
                    blendValueLabel.text = "$progress %"
                    schedulePreviewRefresh()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        })

        // Blend center (default 50%)
        card.addView(TextView(this).apply {
            tag = "center_label"
            text = "Centro de fundido:"
            setTextColor(0xFF455A64.toInt())
            textSize = 13f
            setPadding(0, dp(10), 0, dp(4))
        })
        centerValueLabel = TextView(this).apply {
            tag = "center_value"
            text = "${(blendCenter * 100).toInt()} %"
            setTextColor(0xFF455A64.toInt())
            textSize = 12f
            gravity = Gravity.END
        }
        card.addView(centerValueLabel)
        card.addView(SeekBar(this).apply {
            tag = "center_seek"
            max = 100
            progress = (blendCenter * 100).toInt().coerceIn(0, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    blendCenter = progress / 100f
                    centerValueLabel.text = "$progress %"
                    schedulePreviewRefresh()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        })

        content.addView(card)
        updateGradientExtrasVisibility(card)

        content.addView(TextView(this).apply {
            text = "Ejemplos:\n\$df(hh:mm)\$\n\$df(hh:mm:ss)\$\n\$df(EEEE)\$, \$df(dd)\$ \$df(MMM)\$ \$df(yyyy)\$\n\$df(dd/MMM/yyyy)\$"
            setTextColor(0xCCFFFFFF.toInt())
            textSize = 12f
            setPadding(0, dp(14), 0, 0)
        })

        root.addView(scroll)
        setContentView(root)
        applyFont()
        refreshPreview()
    }

    private fun updateGradientExtrasVisibility(card: LinearLayout) {
        val vis = if (gradient) View.VISIBLE else View.GONE
        listOf(
            "grad_orient_label", "grad_orient_group",
            "blend_label", "blend_value", "blend_seek",
            "center_label", "center_value", "center_seek"
        ).forEach { tag ->
            card.findViewWithTag<View>(tag)?.visibility = vis
        }
    }

    private fun buildAlignGrid(): LinearLayout {
        val density = resources.displayMetrics.density
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val cells = arrayOf(
            intArrayOf(Gravity.TOP or Gravity.START, Gravity.TOP or Gravity.CENTER_HORIZONTAL, Gravity.TOP or Gravity.END),
            intArrayOf(Gravity.CENTER_VERTICAL or Gravity.START, Gravity.CENTER, Gravity.CENTER_VERTICAL or Gravity.END),
            intArrayOf(Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, Gravity.BOTTOM or Gravity.END)
        )
        for (row in cells) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (g in row) {
                val cell = View(this).apply {
                    val size = (28 * density).toInt()
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        setMargins((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (g == align) 0xFF00E5FF.toInt() else 0xFF90A4AE.toInt())
                    }
                    isClickable = true
                    setOnClickListener {
                        align = g
                        for (i in 0 until grid.childCount) {
                            val r = grid.getChildAt(i) as LinearLayout
                            for (j in 0 until r.childCount) {
                                val v = r.getChildAt(j)
                                val gg = cells[i][j]
                                (v.background as GradientDrawable).setColor(
                                    if (gg == align) 0xFF00E5FF.toInt() else 0xFF90A4AE.toInt()
                                )
                            }
                        }
                        applyPreviewAlign()
                        refreshPreview()
                    }
                }
                rowLayout.addView(cell)
            }
            grid.addView(rowLayout)
        }
        return grid
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
        handler.removeCallbacks(throttledRefresh)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(throttledRefresh)
        evalExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun rebuildColorRow(card: LinearLayout) {
        val row = card.findViewWithTag<LinearLayout>("color_row") ?: return
        row.removeAllViews()
        row.addView(colorChip("C1", color1) { c ->
            color1 = c
            refreshPreview()
            rebuildColorRow(card)
        })
        if (gradient) {
            row.addView(colorChip("C2", color2) { c ->
                color2 = c
                refreshPreview()
                rebuildColorRow(card)
            })
        }
    }

    private fun colorChip(title: String, color: Int, onPick: (Int) -> Unit): View {
        val density = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, dp(16), 0)
            addView(TextView(this@ModularWidgetEditorActivity).apply {
                text = title
                setTextColor(0xFF212121.toInt())
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, 0, dp(8), 0)
            })
            addView(TextView(this@ModularWidgetEditorActivity).apply {
                text = String.format("#%06X", color and 0xFFFFFF)
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 13f
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = 16f * density
                    setColor(color)
                }
                setOnClickListener { showColorPicker("Color $title", color, onPick) }
            })
        }
    }

    private fun showColorPicker(title: String, initial: Int, onPick: (Int) -> Unit) {
        val density = resources.displayMetrics.density
        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }
        val previewBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40)).apply {
                bottomMargin = dp(12)
            }
            background = GradientDrawable().apply {
                cornerRadius = 8f * density
                setColor(Color.HSVToColor(hsv))
            }
        }
        panel.addView(previewBar)
        fun refresh() {
            (previewBar.background as GradientDrawable).setColor(Color.HSVToColor(hsv))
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
                            refresh()
                        }
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            })
        }
        addSlider("Hue", 360, hsv[0].toInt()) { hsv[0] = it.toFloat() }
        addSlider("Saturation", 100, (hsv[1] * 100).toInt()) { hsv[1] = it / 100f }
        addSlider("Brightness", 100, (hsv[2] * 100).toInt()) { hsv[2] = it / 100f }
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

    private fun pickFont() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        "font/ttf", "font/otf", "application/x-font-ttf",
                        "application/x-font-otf", "application/octet-stream"
                    )
                )
            }
            startActivityForResult(intent, REQ_FONT)
        } catch (_: Exception) {
            Toast.makeText(this, "No se pudo abrir el selector de archivos", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FONT || resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {}
        try {
            val dir = File(filesDir, "modular_fonts").apply { mkdirs() }
            val name = queryDisplayName(uri) ?: "font_${System.currentTimeMillis()}.ttf"
            val dest = File(dir, name)
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            fontPath = dest.absolutePath
            fontBtn.text = fontLabel()
            applyFont()
            refreshPreview()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo cargar la fuente", Toast.LENGTH_SHORT).show()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fontLabel(): String {
        if (fontPath.isBlank()) return "Fuente de sistema"
        return File(fontPath).name.ifBlank { "Fuente personalizada" }
    }

    private fun applyFont() {
        try {
            if (fontPath.isNotBlank() && File(fontPath).exists()) {
                preview.typeface = Typeface.createFromFile(fontPath)
            } else {
                preview.typeface = Typeface.DEFAULT
            }
        } catch (_: Exception) {
            preview.typeface = Typeface.DEFAULT
        }
    }

    /** Position the text block inside the preview card (9-point align). */
    private fun applyPreviewAlign() {
        val lp = preview.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        lp.width = FrameLayout.LayoutParams.WRAP_CONTENT
        lp.height = FrameLayout.LayoutParams.WRAP_CONTENT
        lp.gravity = align
        preview.layoutParams = lp
        // Horizontal text alignment inside the block for multi-line formulas
        val hAlign = when {
            align and Gravity.START == Gravity.START -> Gravity.START
            align and Gravity.END == Gravity.END -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }
        preview.gravity = hAlign or Gravity.CENTER_VERTICAL
    }

    /**
     * Gradient in **parent (preview card) space**, converted to the TextView's local
     * coordinates. Top/bottom alignment therefore moves glyphs through the same
     * C1→C2 field as on the desktop widget.
     */
    private fun applyGradientIfNeeded() {
        if (!gradient) {
            // Always clear shader + force redraw so Simple mode updates instantly
            preview.paint.shader = null
            cachedShaderKey = "solid"
            preview.setTextColor(color1)
            preview.invalidate()
            return
        }
        val pw = (previewCard.width - previewCard.paddingLeft - previewCard.paddingRight)
            .coerceAtLeast(1)
        val ph = (previewCard.height - previewCard.paddingTop - previewCard.paddingBottom)
            .coerceAtLeast(1)
        if (pw <= 1 || ph <= 1) return
        val lx = preview.x
        val ly = preview.y
        val s = blendStrength.coerceIn(0f, 1f)
        val c = blendCenter.coerceIn(0f, 1f)
        val key = "$color1|$color2|$s|$c|$gradientVertical|$pw|$ph|${lx.toInt()}|${ly.toInt()}"
        if (key == cachedShaderKey && preview.paint.shader != null) return
        cachedShaderKey = key
        val half = (s * 0.5f).coerceAtLeast(0.001f)
        val p0 = (c - half).coerceIn(0f, 1f)
        val p1 = (c + half).coerceIn(0f, 1f)
        val positions = floatArrayOf(0f, p0, p1, 1f)
        val colors = intArrayOf(color1, color1, color2, color2)
        val shader = if (gradientVertical) {
            LinearGradient(0f, -ly, 0f, ph - ly, colors, positions, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(-lx, 0f, pw - lx, 0f, colors, positions, Shader.TileMode.CLAMP)
        }
        preview.setTextColor(color1)
        preview.paint.shader = shader
        preview.invalidate()
    }

    /**
     * @param full true = style/align/size/gradient (user changed a control);
     *             false = light tick, only update formula text when it changes.
     */
    private fun refreshPreview(full: Boolean = true) {
        formula = formulaEdit.text?.toString() ?: formula
        if (evaluating && !full) return
        evaluating = true
        val formulaSnapshot = formula
        // Evaluate off the main thread (single worker — no thread-per-frame)
        evalExecutor.execute {
            val text = try {
                FormulaEngine.evaluate(formulaSnapshot, applicationContext)
            } catch (_: Exception) {
                formulaSnapshot
            }.ifBlank { " " }
            handler.post {
                evaluating = false
                if (isFinishing) return@post
                val textChanged = text != lastPreviewText
                if (textChanged) {
                    lastPreviewText = text
                    preview.text = text
                }
                if (full) {
                    applyPreviewAlign()
                    cachedAlign = align
                    if (textSizeSp != cachedSizeSp) {
                        cachedSizeSp = textSizeSp
                        preview.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
                        preview.scaleX = 1f
                        preview.scaleY = 1f
                    }
                    cachedShaderKey = "" // force gradient rebuild when controls change
                    preview.post { applyGradientIfNeeded() }
                } else if (textChanged) {
                    preview.post { applyGradientIfNeeded() }
                }
            }
        }
    }

    private fun saveAndFinish() {
        formula = formulaEdit.text?.toString()?.ifBlank { "\$df(hh:mm)\$" } ?: "\$df(hh:mm)\$"
        setResult(Activity.RESULT_OK, Intent().apply {
            putExtra(EXTRA_ITEM_ID, intent.getStringExtra(EXTRA_ITEM_ID))
            putExtra(RESULT_FORMULA, formula)
            putExtra(RESULT_FONT_PATH, fontPath)
            putExtra(RESULT_COLOR1, color1)
            putExtra(RESULT_COLOR2, color2)
            putExtra(RESULT_GRADIENT, gradient)
            putExtra(RESULT_TEXT_SIZE, textSizeSp)
            putExtra(RESULT_BLEND, blendStrength)
            putExtra(RESULT_BLEND_CENTER, blendCenter)
            putExtra(RESULT_GRAD_VERTICAL, gradientVertical)
            putExtra(RESULT_ALIGN, align)
        })
        finish()
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        setTextColor(0xFF455A64.toInt())
        textSize = 13f
        setPadding(0, dp(10), 0, dp(4))
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private class SimpleTextWatcher(val onChange: () -> Unit) : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: android.text.Editable?) {
            onChange()
        }
    }
}
