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

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.drawable.Drawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.hypot

/**
 * Nova-style expandable widget browser grouped by app.
 * Supports tap-to-place and long-press-to-drag.
 */
class WidgetPickerSheet(
    private val context: Context,
    private val columns: Int,
    private val onPick: (AppWidgetProviderInfo, spanX: Int, spanY: Int) -> Unit,
    private val onLongPressDrag: ((AppWidgetProviderInfo, spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    private val showSearchBar: Boolean = true,
    /** Desktop cell size in px — must match HomeActivity grid for correct span labels. */
    private val cellWidthPx: Int = 0,
    private val cellHeightPx: Int = 0,
    private val maxRows: Int = 8,
    /** Optional: place an empty Widget Stack (Romaster custom). */
    private val onPickStack: (() -> Unit)? = null,
    /** Long-press drag of the Widget Stack entry onto the desktop. */
    private val onLongPressDragStack: ((spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Tap to place the animated GIF widget (2×2). */
    private val onPickGif: (() -> Unit)? = null,
    /** Long-press drag of the GIF widget entry. */
    private val onLongPressDragGif: ((spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Tap to place the futuristic clock widget (5×2). */
    private val onPickClock: (() -> Unit)? = null,
    /** Long-press drag of the clock widget entry. */
    private val onLongPressDragClock: ((spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Tap to place the modular formula widget (4×2). */
    private val onPickModular: (() -> Unit)? = null,
    /** Long-press drag of the modular formula widget. */
    private val onLongPressDragModular: ((spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Tap to place the App Drawer shortcut icon (1×1). */
    private val onPickDrawer: (() -> Unit)? = null,
    /** Long-press drag of the App Drawer shortcut onto desktop/dock. */
    private val onLongPressDragDrawer: ((spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Tap to place a saved assembled module group. */
    private val onPickAssembly: ((com.romaster.launcher.data.AssembledModuleStore.Assembly) -> Unit)? = null,
    /** Long-press-drag an assembly from the picker onto the desktop. */
    private val onLongPressDragAssembly: ((com.romaster.launcher.data.AssembledModuleStore.Assembly, spanX: Int, spanY: Int, event: MotionEvent) -> Unit)? = null,
    /** Delete a saved assembly template from the picker context menu. */
    private val onDeleteAssembly: ((com.romaster.launcher.data.AssembledModuleStore.Assembly) -> Unit)? = null
) {
    private data class Entry(
        val info: AppWidgetProviderInfo,
        val label: String,
        val preview: Drawable?,
        val spanX: Int,
        val spanY: Int
    )

    private data class Group(
        val packageName: String,
        val appLabel: String,
        val appIcon: Drawable?,
        val entries: List<Entry>
    )

    companion object {
        private const val PROVIDER_CACHE_TTL_MS = 45_000L
        @Volatile private var providerGroupsCache: List<Group>? = null
        @Volatile private var providerGroupsCacheAtMs: Long = 0L

        /** Call after package install/uninstall so the next open of the picker rebuilds. */
        fun invalidateProviderCache() {
            providerGroupsCache = null
            providerGroupsCacheAtMs = 0L
        }
    }

    /** ScrollView of the list — used by HomeActivity to know if at top for swipe-down close. */
    var listScrollView: ScrollView? = null
        private set

    /** Set after attachTo — filter the list from an external search field. */
    var filterFunction: ((String) -> Unit)? = null
        private set

    fun attachTo(parent: LinearLayout) {
        val density = context.resources.displayMetrics.density
        val mgr = AppWidgetManager.getInstance(context)
        val pm = context.packageManager
        val dm = context.resources.displayMetrics
        // Cached provider list — installedProviders + loadPreview is expensive on mid-range SoCs
        val groups = cachedProviderGroups(mgr, pm, dm)

        parent.removeAllViews()
        parent.orientation = LinearLayout.VERTICAL

        val search = EditText(context).apply {
            hint = "Buscar Widgets"
            setHintTextColor(0xFF888888.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setPadding((16 * density).toInt(), (12 * density).toInt(), (16 * density).toInt(), (12 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 24f * density
                setColor(0xFF2C2C2E.toInt())
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins((16 * density).toInt(), (4 * density).toInt(), (16 * density).toInt(), (12 * density).toInt())
            layoutParams = lp
        }
        if (showSearchBar) {
            parent.addView(search)
        }

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        listScrollView = scroll
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), (32 * density).toInt())
        }
        scroll.addView(list)
        parent.addView(scroll)

        fun rebuild(filter: String) {
            list.removeAllViews()
            val q = filter.trim().lowercase()

            // ── Romaster Widgets (always first, collapsed like other groups) ──
            val assemblies = if (onPickAssembly != null) {
                try {
                    com.romaster.launcher.data.AssembledModuleStore.list(context)
                } catch (_: Exception) {
                    emptyList()
                }
            } else emptyList()
            val showAssemblies = onPickAssembly != null && assemblies.isNotEmpty() && (
                q.isEmpty() || q.contains("romaster") || q.contains("ensam") || q.contains("modul") ||
                    assemblies.any { it.name.lowercase().contains(q) }
                )
            if ((onPickStack != null || onPickGif != null || onPickClock != null || onPickModular != null || onPickDrawer != null || showAssemblies) && (q.isEmpty() || q.contains("pila") ||
                    q.contains("stack") || q.contains("romaster") || q.contains("gif") || q.contains("caj") || q.contains("drawer") || q.contains("apps") ||
                    q.contains("reloj") || q.contains("modular") || q.contains("clock") || q.contains("hora") || q.contains("ensam") || showAssemblies))
            {
                var romExpanded = q.isNotEmpty()
                var romCount = 0
                if (onPickStack != null || onLongPressDragStack != null) romCount++
                if (onPickGif != null || onLongPressDragGif != null) romCount++
                if (onPickDrawer != null || onLongPressDragDrawer != null) romCount++
                if (onPickClock != null || onLongPressDragClock != null) romCount++
                if (onPickModular != null || onLongPressDragModular != null) romCount++
                if (showAssemblies) romCount += assemblies.size
                val romHeader = makeRomasterHeader(density, romExpanded, romCount)
                val romBody = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    visibility = if (romExpanded) View.VISIBLE else View.GONE
                    setPadding((8 * density).toInt(), 0, (8 * density).toInt(), (12 * density).toInt())
                }
                val romRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                if (onPickStack != null || onLongPressDragStack != null) {
                    val stack = makeStackEntry(density)
                    stack.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = (6 * density).toInt()
                    }
                    romRow.addView(stack)
                }
                if (onPickGif != null || onLongPressDragGif != null) {
                    if (q.isEmpty() || q.contains("gif") || q.contains("romaster") || q.contains("anim")) {
                        val gif = makeGifEntry(density)
                        gif.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginStart = (6 * density).toInt()
                        }
                        romRow.addView(gif)
                    }
                }
                if (onPickDrawer != null || onLongPressDragDrawer != null) {
                    if (q.isEmpty() || q.contains("caj") || q.contains("drawer") || q.contains("apps") || q.contains("romaster")) {
                        val drawer = makeDrawerEntry(density)
                        drawer.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginStart = (6 * density).toInt()
                        }
                        romRow.addView(drawer)
                    }
                }
                romBody.addView(romRow)
                // Clock + Modular side by side (5×2 cards)
                val hasClock = onPickClock != null || onLongPressDragClock != null
                val hasModular = onPickModular != null || onLongPressDragModular != null
                val showClock = hasClock && (q.isEmpty() || q.contains("reloj") || q.contains("clock") || q.contains("hora") || q.contains("romaster"))
                val showModular = hasModular && (q.isEmpty() || q.contains("modular") || q.contains("formula") || q.contains("reloj") || q.contains("romaster") || q.contains("módulo") || q.contains("modulo"))
                if (showClock || showModular) {
                    val clockRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = (10 * density).toInt() }
                    }
                    if (showClock) {
                        val clock = makeClockEntry(density)
                        clock.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (showModular) marginEnd = (6 * density).toInt()
                        }
                        clockRow.addView(clock)
                    }
                    if (showModular) {
                        val modular = makeModularEntry(density)
                        modular.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (showClock) marginStart = (6 * density).toInt()
                        }
                        clockRow.addView(modular)
                    }
                    romBody.addView(clockRow)
                }
                // Saved assembled module groups
                if (showAssemblies) {
                    var asmRow: LinearLayout? = null
                    var inRow = 0
                    for (asm in assemblies) {
                        if (q.isNotEmpty() && !asm.name.lowercase().contains(q) &&
                            !q.contains("ensam") && !q.contains("romaster") && !q.contains("modul")
                        ) continue
                        if (asmRow == null || inRow >= 2) {
                            asmRow = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { topMargin = (10 * density).toInt() }
                            }
                            romBody.addView(asmRow)
                            inRow = 0
                        }
                        val entry = makeAssemblyEntry(asm, density)
                        entry.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (inRow == 0) marginEnd = (6 * density).toInt()
                            else marginStart = (6 * density).toInt()
                        }
                        asmRow.addView(entry)
                        inRow++
                    }
                }
                romHeader.setOnClickListener {
                    romExpanded = !romExpanded
                    romBody.visibility = if (romExpanded) View.VISIBLE else View.GONE
                    romHeader.findViewWithTag<TextView>("arrow")?.text = if (romExpanded) "▲" else "▼"
                }
                list.addView(romHeader)
                list.addView(romBody)
            }

            for (g in groups) {
                val filtered = if (q.isEmpty()) g.entries else g.entries.filter {
                    it.label.lowercase().contains(q) || g.appLabel.lowercase().contains(q)
                }
                if (filtered.isEmpty()) continue

                var expanded = q.isNotEmpty()
                val header = makeHeader(g, filtered.size, density)
                val body = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    visibility = if (expanded) View.VISIBLE else View.GONE
                    setPadding((8 * density).toInt(), 0, (8 * density).toInt(), (12 * density).toInt())
                }
                header.setOnClickListener {
                    expanded = !expanded
                    body.visibility = if (expanded) View.VISIBLE else View.GONE
                    header.findViewWithTag<TextView>("arrow")?.text = if (expanded) "▲" else "▼"
                }
                var row: LinearLayout? = null
                filtered.forEachIndexed { index, e ->
                    if (index % 2 == 0) {
                        row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                        }
                        body.addView(row)
                    }
                    val cell = makeWidgetRow(e, density)
                    cell.layoutParams = LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                    )
                    row!!.addView(cell)
                }
                list.addView(header)
                list.addView(body)
            }
        }

        if (showSearchBar) {
            search.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) { rebuild(s?.toString().orEmpty()) }
            })
        }
        // External filter hook for drawer search bar
        filterFunction = { q -> rebuild(q) }
        rebuild("")
    }

    private fun makeRomasterHeader(density: Float, expanded: Boolean = false, widgetCount: Int = 4): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((14 * density).toInt(), (12 * density).toInt(), (14 * density).toInt(), (12 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(0xFF1A3A5C.toInt())
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = (8 * density).toInt()
            layoutParams = lp
            isClickable = true
            isFocusable = true

            val icon = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams((36 * density).toInt(), (36 * density).toInt()).apply {
                    marginEnd = (12 * density).toInt()
                }
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                try {
                    setImageDrawable(context.packageManager.getApplicationIcon(context.packageName))
                } catch (_: Exception) {
                    setImageResource(android.R.drawable.ic_menu_manage)
                }
            }
            addView(icon)

            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(TextView(context).apply {
                text = "Romaster Widgets"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 15f
            })
            texts.addView(TextView(context).apply {
                text = if (widgetCount == 1) "1 widget" else "$widgetCount widgets"
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 12f
            })
            addView(texts)

            addView(TextView(context).apply {
                tag = "arrow"
                text = if (expanded) "▲" else "▼"
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 14f
            })
        }
    }

    private fun makeStackEntry(density: Float): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
            isClickable = true
            isFocusable = true
        }
        val preview = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (96 * density).toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(0xFF2A4A6A.toInt())
            }
            val layers = TextView(context).apply {
                text = "☰"
                textSize = 36f
                setTextColor(0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            addView(layers)
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = "Pila de Widgets"
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, (6 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "4 × 2"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickStack?.invoke() }
        attachLongPressDrag(root, 4, 2) { sx, sy, ev ->
            onLongPressDragStack?.invoke(sx, sy, ev)
        }
        return root
    }

    private fun makeGifEntry(density: Float): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(0xFF1E2A3A.toInt())
            }
        }
        val preview = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (88 * density).toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(0xFF3A2A5A.toInt())
            }
            val label = TextView(context).apply {
                text = "IMG/GIF"
                textSize = 28f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            addView(label)
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = "Imágenes & Gif's Animados"
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, (6 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "2 × 2"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickGif?.invoke() }
        attachLongPressDrag(root, 2, 2) { sx, sy, ev ->
            onLongPressDragGif?.invoke(sx, sy, ev)
        }
        return root
    }


    
    private fun makeClockEntry(density: Float): View {
        // Full-width card approximating a 5×2 desktop footprint
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 16f * density
                setColor(0xFF0A1628.toInt())
                setStroke((1 * density).toInt(), 0x3340C4FF)
            }
        }
        // Preview height ≈ 2 cells; width fills the row (≈5 cells)
        val previewH = when {
            cellHeightPx > 0 -> (cellHeightPx * 2 * 0.85f).toInt().coerceIn((72 * density).toInt(), (140 * density).toInt())
            else -> (100 * density).toInt()
        }
        val preview = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                previewH
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                orientation = android.graphics.drawable.GradientDrawable.Orientation.TL_BR
                setColors(intArrayOf(0xFF0B1C2E.toInt(), 0xFF12324A.toInt()))
            }
            addView(TextView(context).apply {
                text = android.text.format.DateFormat.format("HH:mm", java.util.Date())
                textSize = 42f
                setTypeface(android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL))
                setTextColor(0xFFE8F7FF.toInt())
                gravity = Gravity.CENTER
                setShadowLayer(16f, 0f, 0f, 0xCC00E5FF.toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
            addView(TextView(context).apply {
                text = android.text.format.DateFormat.format("EEE d MMM", java.util.Date()).toString()
                textSize = 13f
                setTextColor(0xFF90CAF9.toInt())
                gravity = Gravity.CENTER
                setPadding(0, (2 * density).toInt(), 0, 0)
            })
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = "Reloj Romaster"
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, (8 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "5 × 2"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickClock?.invoke() }
        attachLongPressDrag(root, 5, 2) { sx, sy, ev ->
            onLongPressDragClock?.invoke(sx, sy, ev)
        }
        return root
    }

    private fun makeModularEntry(density: Float): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 16f * density
                setColor(0xFF0A1628.toInt())
                setStroke((1 * density).toInt(), 0x3340C4FF)
            }
        }
        val previewH = when {
            cellHeightPx > 0 -> (cellHeightPx * 2 * 0.85f).toInt().coerceIn((72 * density).toInt(), (140 * density).toInt())
            else -> (100 * density).toInt()
        }
        val formula = "\$df(hh:mm)\$"
        val evaluated = try {
            com.romaster.launcher.formula.FormulaEngine.evaluate(formula, context)
        } catch (_: Exception) {
            "--:--"
        }
        val preview = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                previewH
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                orientation = android.graphics.drawable.GradientDrawable.Orientation.TL_BR
                setColors(intArrayOf(0xFF0B1C2E.toInt(), 0xFF12324A.toInt()))
            }
            addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    (52 * density).toInt(),
                    (52 * density).toInt(),
                    Gravity.CENTER
                ).apply { bottomMargin = (10 * density).toInt() }
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageResource(com.romaster.launcher.R.drawable.ic_modular_widget)
            })
            // Superimposed formula + live result, e.g. $df(hh:mm)$: 22:47
            addView(TextView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                )
                text = "$formula: $evaluated"
                textSize = 10f
                setTextColor(0xFF90CAF9.toInt())
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, (6 * density).toInt())
                maxLines = 1
                setShadowLayer(6f, 0f, 0f, 0xCC000000.toInt())
            })
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = "Widget modular"
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, (8 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "4 × 2"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickModular?.invoke() }
        attachLongPressDrag(root, 4, 2) { sx, sy, ev ->
            onLongPressDragModular?.invoke(sx, sy, ev)
        }
        return root
    }

    private fun makeAssemblyEntry(
        asm: com.romaster.launcher.data.AssembledModuleStore.Assembly,
        density: Float
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 16f * density
                setColor(0xFF121212.toInt())
                setStroke((1 * density).toInt(), 0x3340C4FF)
            }
        }
        // Larger preview: prefer aspect ratio of the assembly, fill the card
        val aspect = if (asm.totalH > 0) asm.totalW.toFloat() / asm.totalH.toFloat() else 1.6f
        val previewH = when {
            cellHeightPx > 0 -> (cellHeightPx * 2.4f).toInt().coerceIn((110 * density).toInt(), (180 * density).toInt())
            else -> (140 * density).toInt()
        }
        // Width follows assembly aspect so the frame is not stretched vs desktop
        val previewW = (previewH * aspect).toInt().coerceAtLeast((80 * density).toInt())
        val preview = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(previewW, previewH).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            try {
                val f = java.io.File(asm.previewPath)
                if (f.exists()) {
                    val bmp = android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                    if (bmp != null) setImageBitmap(bmp)
                }
            } catch (_: Exception) {}
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = asm.name
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, (8 * density).toInt(), 0, 0)
            maxLines = 2
        })
        val cw = cellWidthPx.coerceAtLeast(1)
        val ch = cellHeightPx.coerceAtLeast(1)
        val sx = ((asm.totalW + cw - 1) / cw).coerceAtLeast(1)
        val sy = ((asm.totalH + ch - 1) / ch).coerceAtLeast(1)
        root.addView(TextView(context).apply {
            text = "$sx × $sy · ensamble"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickAssembly?.invoke(asm) }
        // Long-press: move → drag to desktop; release without move → Eliminar menu
        attachAssemblyLongPress(root, asm, sx, sy)
        return root
    }

    private fun attachAssemblyLongPress(
        root: View,
        asm: com.romaster.launcher.data.AssembledModuleStore.Assembly,
        spanX: Int,
        spanY: Int
    ) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        val longTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var downX = 0f
        var downY = 0f
        var armed = false
        var started = false
        val arm = Runnable {
            armed = true
            try {
                root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {}
            root.animate().scaleX(1.05f).scaleY(1.05f).setDuration(80).start()
        }
        root.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    armed = false
                    started = false
                    v.postDelayed(arm, longTimeout)
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dist = hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble()).toFloat()
                    if (!armed && dist > touchSlop) {
                        v.removeCallbacks(arm)
                    }
                    if (armed && !started && dist > touchSlop) {
                        started = true
                        v.removeCallbacks(arm)
                        onLongPressDragAssembly?.invoke(asm, spanX, spanY, ev)
                        return@setOnTouchListener true
                    }
                    started
                }
                MotionEvent.ACTION_UP -> {
                    v.removeCallbacks(arm)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    if (armed && !started) {
                        // Long-press without drag → context menu with Eliminar
                        showAssemblyContextMenu(v, asm)
                        true
                    } else {
                        started
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(arm)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    started
                }
                else -> false
            }
        }
    }

    private fun showAssemblyContextMenu(
        anchor: View,
        asm: com.romaster.launcher.data.AssembledModuleStore.Assembly
    ) {
        if (onDeleteAssembly == null) return
        val density = context.resources.displayMetrics.density
        // Custom floating panel (same style as desktop menus) — avoids PopupMenu
        // forceShowIcon truncation / broken icon layout.
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                (14 * density).toInt(), (12 * density).toInt(),
                (18 * density).toInt(), (12 * density).toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(0xF01A1A1A.toInt())
                setStroke((1 * density).toInt(), 0x33FFFFFF)
            }
            elevation = 20f * density
            isClickable = true
            isFocusable = true
        }
        panel.addView(ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                (22 * density).toInt(), (22 * density).toInt()
            ).apply { marginEnd = (12 * density).toInt() }
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                setImageResource(com.romaster.launcher.R.drawable.icon_delete)
            } catch (_: Exception) {
                try { setImageResource(android.R.drawable.ic_menu_delete) } catch (_: Exception) {}
            }
            imageAlpha = 230
        })
        panel.addView(TextView(context).apply {
            text = "Eliminar"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            maxLines = 1
        })
        val popup = android.widget.PopupWindow(
            panel,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            isOutsideTouchable = true
            isFocusable = true
            elevation = 24f * density
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        }
        panel.setOnClickListener {
            popup.dismiss()
            onDeleteAssembly?.invoke(asm)
        }
        // Measure, then place near anchor toward free space
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val pw = panel.measuredWidth
        val ph = panel.measuredHeight
        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val screenW = context.resources.displayMetrics.widthPixels
        val screenH = context.resources.displayMetrics.heightPixels
        var x = loc[0] + (anchor.width - pw) / 2
        var y = loc[1] + anchor.height - (8 * density).toInt()
        // Prefer above the card if not enough room below
        if (y + ph > screenH - (24 * density).toInt()) {
            y = loc[1] - ph - (8 * density).toInt()
        }
        x = x.coerceIn((8 * density).toInt(), (screenW - pw - 8 * density).toInt())
        y = y.coerceAtLeast((8 * density).toInt())
        try {
            popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        } catch (_: Exception) {
            try { popup.showAsDropDown(anchor, 0, 0) } catch (_: Exception) {}
        }
    }

    private fun makeDrawerEntry(density: Float): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
            isClickable = true
            isFocusable = true
        }
        val preview = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (88 * density).toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(0xFF1A3A4A.toInt())
            }
            val icon = ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    (48 * density).toInt(),
                    (48 * density).toInt(),
                    Gravity.CENTER
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
                try {
                    setImageResource(com.romaster.launcher.R.drawable.ic_apps)
                } catch (_: Exception) {
                }
                setColorFilter(0xCCFFFFFF.toInt())
            }
            addView(icon)
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = "Cajón de apps"
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, (6 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "1 × 1"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })
        root.setOnClickListener { onPickDrawer?.invoke() }
        attachLongPressDrag(root, 1, 1) { sx, sy, ev ->
            onLongPressDragDrawer?.invoke(sx, sy, ev)
        }
        return root
    }

    private fun attachLongPressDrag(
        root: View,
        spanX: Int,
        spanY: Int,
        onDrag: (Int, Int, MotionEvent) -> Unit
    ) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        val longTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var downX = 0f
        var downY = 0f
        var armed = false
        var started = false
        val arm = Runnable {
            armed = true
            try {
                root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {}
            root.animate().scaleX(1.05f).scaleY(1.05f).setDuration(80).start()
        }
        root.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    armed = false
                    started = false
                    v.postDelayed(arm, longTimeout)
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dist = hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble()).toFloat()
                    if (!armed && dist > touchSlop) {
                        v.removeCallbacks(arm)
                    }
                    if (armed && !started && dist > touchSlop) {
                        started = true
                        v.removeCallbacks(arm)
                        onDrag(spanX, spanY, ev)
                        return@setOnTouchListener true
                    }
                    started
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(arm)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    started
                }
                else -> false
            }
        }
    }

    private fun makeHeader(g: Group, count: Int, density: Float): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((14 * density).toInt(), (12 * density).toInt(), (14 * density).toInt(), (12 * density).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(0xFF2C2C2E.toInt())
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = (8 * density).toInt()
            layoutParams = lp

            val icon = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams((36 * density).toInt(), (36 * density).toInt()).apply {
                    marginEnd = (12 * density).toInt()
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageDrawable(g.appIcon)
            }
            addView(icon)

            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(TextView(context).apply {
                text = g.appLabel
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 15f
            })
            texts.addView(TextView(context).apply {
                text = if (count == 1) "1 widget" else "$count widgets"
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 12f
            })
            addView(texts)

            addView(TextView(context).apply {
                tag = "arrow"
                text = "▼"
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 14f
            })
        }
    }

    private fun makeWidgetRow(e: Entry, density: Float): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding((8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt(), (8 * density).toInt())
            isClickable = true
            isFocusable = true
        }
        val preview = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (96 * density).toInt()
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setImageDrawable(e.preview)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 12f * density
                setColor(0xFF3A3A3C.toInt())
            }
            setPadding((6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt(), (6 * density).toInt())
        }
        root.addView(preview)
        root.addView(TextView(context).apply {
            text = e.label
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, (6 * density).toInt(), 0, 0)
        })
        root.addView(TextView(context).apply {
            text = "${e.spanX} × ${e.spanY}"
            setTextColor(0xFF888888.toInt())
            textSize = 11f
            gravity = Gravity.CENTER
        })

        root.setOnClickListener { onPick(e.info, e.spanX, e.spanY) }

        // Long-press → drag onto desktop
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        val longTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var downX = 0f
        var downY = 0f
        var armed = false
        var started = false
        val arm = Runnable {
            armed = true
            try {
                root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            } catch (_: Exception) {}
            root.animate().scaleX(1.05f).scaleY(1.05f).setDuration(80).start()
        }
        root.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    armed = false
                    started = false
                    v.postDelayed(arm, longTimeout)
                    false // allow click
                }
                MotionEvent.ACTION_MOVE -> {
                    val dist = hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble()).toFloat()
                    if (!armed && dist > touchSlop) {
                        v.removeCallbacks(arm)
                    }
                    if (armed && !started && dist > touchSlop) {
                        started = true
                        v.removeCallbacks(arm)
                        onLongPressDrag?.invoke(e.info, e.spanX, e.spanY, ev)
                        return@setOnTouchListener true
                    }
                    started
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(arm)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    started
                }
                else -> false
            }
        }
        return root
    }

    private fun cachedProviderGroups(
        mgr: AppWidgetManager,
        pm: android.content.pm.PackageManager,
        dm: DisplayMetrics
    ): List<Group> {
        val now = android.os.SystemClock.elapsedRealtime()
        val hit = providerGroupsCache
        if (hit != null && now - providerGroupsCacheAtMs < PROVIDER_CACHE_TTL_MS) {
            return hit
        }
        val built = buildGroups(mgr, pm, dm)
        providerGroupsCache = built
        providerGroupsCacheAtMs = now
        return built
    }

    private fun buildGroups(
        mgr: AppWidgetManager,
        pm: android.content.pm.PackageManager,
        dm: DisplayMetrics
    ): List<Group> {
        val providers = try { mgr.installedProviders } catch (_: Exception) { emptyList() }
        val byPkg = linkedMapOf<String, MutableList<Entry>>()
        val appLabels = hashMapOf<String, String>()
        val appIcons = hashMapOf<String, Drawable?>()
        for (info in providers) {
            val pkg = info.provider.packageName
            val label = try { info.loadLabel(pm).toString() } catch (_: Exception) { pkg }
            val preview = loadPreview(info, dm)
            val (sx, sy) = spansFor(info, dm)
            byPkg.getOrPut(pkg) { mutableListOf() }.add(Entry(info, label, preview, sx, sy))
            if (pkg !in appLabels) {
                try {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    appLabels[pkg] = pm.getApplicationLabel(ai).toString()
                    appIcons[pkg] = pm.getApplicationIcon(ai)
                } catch (_: Exception) {
                    appLabels[pkg] = pkg
                    appIcons[pkg] = null
                }
            }
        }
        return byPkg.map { (pkg, entries) ->
            Group(pkg, appLabels[pkg] ?: pkg, appIcons[pkg], entries.sortedBy { it.label.lowercase() })
        }.sortedBy { it.appLabel.lowercase() }
    }

    private fun spansFor(info: AppWidgetProviderInfo, dm: DisplayMetrics): Pair<Int, Int> {
        val maxC = columns.coerceAtLeast(1)
        val maxR = maxRows.coerceAtLeast(1)
        val cw = when {
            cellWidthPx > 1 -> cellWidthPx
            else -> (dm.widthPixels / maxC).coerceAtLeast(1)
        }
        val ch = when {
            cellHeightPx > 1 -> cellHeightPx
            // Fallback: cells are taller than wide on phones; do NOT reuse width.
            else -> (cw * 1.3f).toInt().coerceAtLeast(1)
        }
        // Prefer provider-declared target cells (API 31+), then grow so the
        // reserved cells actually cover minWidth/minHeight. Google News Glance
        // often declares targetCell=1×1 while minWidth≈368px → stays on "Cargando…".
        var sx = 1
        var sy = 1
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            try {
                val tx = info.targetCellWidth
                val ty = info.targetCellHeight
                if (tx > 0 && ty > 0) {
                    sx = tx.coerceIn(1, maxC)
                    sy = ty.coerceIn(1, maxR)
                }
            } catch (_: Exception) {}
        }
        if (sx == 1 && sy == 1 && (info.minWidth > 0 || info.minHeight > 0)) {
            sx = kotlin.math.ceil(info.minWidth.toDouble() / cw).toInt().coerceIn(1, maxC)
            sy = kotlin.math.ceil(info.minHeight.toDouble() / ch).toInt().coerceIn(1, maxR)
        }
        // Always grow to satisfy min px (safe: only expands, never full-grid)
        while (sx < maxC && sx * cw < info.minWidth) sx++
        while (sy < maxR && sy * ch < info.minHeight) sy++
        return sx to sy
    }

    private fun loadPreview(info: AppWidgetProviderInfo, dm: DisplayMetrics): Drawable? {
        return try {
            @Suppress("DEPRECATION")
            val preview = info.loadPreviewImage(context, dm.densityDpi)
            preview ?: info.loadIcon(context, dm.densityDpi)
        } catch (_: Exception) {
            try { info.loadIcon(context, dm.densityDpi) } catch (_: Exception) { null }
        }
    }
}
