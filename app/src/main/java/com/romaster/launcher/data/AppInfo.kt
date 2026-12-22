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

package com.romaster.launcher.data

import android.graphics.drawable.Drawable

/**
 * Represents an installed application that can be launched.
 */
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?,
    val isSystemApp: Boolean = false
) {
    val uniqueId: String
        get() = "$packageName/$activityName"
}

/**
 * Member of a desktop folder.
 */
data class FolderMember(
    val packageName: String,
    val activityName: String,
    val label: String
) {
    val uniqueId: String get() = "$packageName/$activityName"
}

/**
 * One member of a widget stack (provider component + host id).
 */
data class StackWidgetMember(
    val packageName: String,
    val className: String,
    var appWidgetId: Int = -1
) {
    val providerKey: String get() = "$packageName/$className"
}

/**
 * Represents an icon placed on the home screen (desktop, dock or folder).
 */
data class HomeItem(
    val id: String,
    val packageName: String = "",
    val activityName: String = "",
    val label: String = "",
    var screen: Int = 0,
    var cellX: Int = 0,
    var cellY: Int = 0,
    var spanX: Int = 1,
    var spanY: Int = 1,
    var isDock: Boolean = false,
    var isFolder: Boolean = false,
    var folderName: String = "Carpeta",
    var folderMembers: MutableList<FolderMember> = mutableListOf(),
    /** True when this item is an App Widget hosted on the desktop */
    var isWidget: Boolean = false,
    /** AppWidgetHost id allocated for this widget (-1 if none) */
    var appWidgetId: Int = -1,
    /** True when this item is a Widget Stack (multiple widgets in one cell) */
    var isWidgetStack: Boolean = false,
    /** Members of the stack (order = page order). Empty stack shows the + placeholder. */
    var stackMembers: MutableList<StackWidgetMember> = mutableListOf(),
    /** true = vertical swipe (default, Action-style); false = horizontal */
    var stackSwipeVertical: Boolean = true,
    /** Current visible page index inside the stack */
    var stackCurrentPage: Int = 0,
    /** Page transition for this stack: same keys as desktop pageTransition. */
    var stackTransition: String = "simple",
    /** True when this is the custom animated-GIF widget */
    var isGifWidget: Boolean = false,
    /** True when this is the built-in futuristic clock/date widget */
    var isClockWidget: Boolean = false,
    /** True when this is the modular formula-based text widget (KWGT-style $df$ etc.) */
    var isModularWidget: Boolean = false,
    /**
     * True when this is an assembled group of modular + IMG/GIF members that moves,
     * resizes and layers as a single widget. Member layout lives in [assemblyJson].
     */
    var isAssembledWidget: Boolean = false,
    /**
     * JSON: { "designW", "designH", "members": [ AssembledModuleStore.Member... ] }
     * Member coordinates are relative to the design-size top-left; resize scales
     * from the geometric center of the assembly.
     */
    var assemblyJson: String = "",
    /** Formula text, e.g. `$df(hh:mm)$` or multi-line with several `$df(...)$` blocks */
    var modularFormula: String = "\$df(hh:mm)\$",
    /** Absolute path to a custom TTF/OTF font, or blank for system default */
    var modularFontPath: String = "",
    /** Primary text color (C1) */
    var modularColor1: Int = 0xFFFFFFFF.toInt(),
    /** Secondary color for gradient (C2) */
    var modularColor2: Int = 0xFF00E5FF.toInt(),
    /** true = gradient C1→C2 (Fundido), false = solid C1 (Normal) */
    var modularGradient: Boolean = false,
    /** Text size in sp (slider 8..200). May overflow widget bounds (clipped). */
    var modularTextSizeSp: Float = 28f,
    /** Blend strength 0..1: 0 = hard split C1|C2, 1 = full soft gradient. */
    var modularBlendStrength: Float = 1f,
    /** Blend transition center 0..1 (0.5 = middle of widget). */
    var modularBlendCenter: Float = 0.5f,
    /** true = vertical gradient, false = horizontal. */
    var modularGradientVertical: Boolean = true,
    /** android.view.Gravity flags for text alignment (9-point). */
    var modularAlign: Int = android.view.Gravity.CENTER,
    /** True when this is a placeable App Drawer shortcut (Nova-style). */
    var isDrawerShortcut: Boolean = false,
    /** Custom icon for drawer shortcut: "" = default, "asset:name.png", or absolute file path. */
    var drawerIconPath: String = "",
    /** Per-icon click animation for drawer shortcut; blank = use global setting. */
    var drawerClickAnim: String = "",
    /** Absolute path to the GIF file under app filesDir (empty until user picks one) */
    var gifPath: String = "",
    /**
     * Optional KLWP-style image formula for IMG/GIF widgets, e.g. `$mi(cover)$`.
     * When non-blank, the widget resolves the formula to a file path / URI and
     * treats the result as the current image (static [gifPath] is ignored).
     */
    var gifFormula: String = "",
    /**
     * How the GIF is shown inside its cell:
     * "fill" | "fit" | "stretch" | "crop" (crop = original pixels, centered, clipped)
     */
    var gifAspectMode: String = "fit",
    /** Relative paint order among widgets on the same page (higher = in front) */
    var zOrder: Int = 0,
    /**
     * Placement mode for widgets:
     * false = snap to desktop grid (cellX/cellY + spanX/spanY)
     * true  = free pixel position (freeX/freeY) and optional freeW/freeH size
     */
    var freePlacement: Boolean = false,
    /** Pixel X/Y of top-left inside desktopContainer when freePlacement */
    var freeX: Float = 0f,
    var freeY: Float = 0f,
    /** Pixel width/height when freePlacement (0 = derive from span) */
    var freeW: Int = 0,
    var freeH: Int = 0,
    /** JSON list of ReactionRecipe for IMG/GIF reactions (empty = none). */
    var reactionsJson: String = "",
    /**
     * Last visual transform from reaction animations.
     * Restored when the widget view is recreated (page change, etc.).
     */
    var animTx: Float = 0f,
    var animTy: Float = 0f,
    var animRot: Float = 0f,
    var animScale: Float = 1f,
    var animAlpha: Float = 1f,
    /**
     * true  = widget drawn above desktop icons (default)
     * false = widget drawn behind desktop icons
     */
    var aboveIcons: Boolean = true
) {
    /** Convenience: this item occupies widget space (single widget, stack, or GIF). */
    val isAnyWidget: Boolean
        get() = isWidget || isWidgetStack || isGifWidget || isClockWidget || isModularWidget || isAssembledWidget
}

/**
 * Simple representation of an available icon pack.
 */
data class IconPackInfo(
    val packageName: String,
    val name: String,
    val icon: Drawable?
)
