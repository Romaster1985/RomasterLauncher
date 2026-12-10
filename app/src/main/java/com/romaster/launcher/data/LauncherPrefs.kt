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

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("romaster_prefs", Context.MODE_PRIVATE)

    var desktopColumns: Int
        get() = prefs.getInt("desktop_columns", 5)
        set(value) {
            prefs.edit().putInt("desktop_columns", value.coerceIn(3, 8)).apply()
        }

    var desktopRows: Int
        get() = prefs.getInt("desktop_rows", 6)
        set(value) {
            prefs.edit().putInt("desktop_rows", value.coerceIn(4, 10)).apply()
        }

    var gridPaddingDp: Int
        get() = prefs.getInt("grid_padding_dp", 8)
        set(value) {
            prefs.edit().putInt("grid_padding_dp", value.coerceIn(0, 32)).apply()
        }

    var desktopIconGapDp: Int
        get() = prefs.getInt("desktop_icon_gap", 4)
        set(value) {
            prefs.edit().putInt("desktop_icon_gap", value.coerceIn(0, 24)).apply()
        }

    var desktopDockGapDp: Int
        get() = prefs.getInt("desktop_dock_gap", 8)
        set(value) {
            prefs.edit().putInt("desktop_dock_gap", value.coerceIn(0, 48)).apply()
        }

    var dockIconGapDp: Int
        get() = prefs.getInt("dock_icon_gap", 10)
        set(value) {
            prefs.edit().putInt("dock_icon_gap", value.coerceIn(0, 32)).apply()
        }

    var desktopIconSizePercent: Int
        get() = prefs.getInt("desktop_icon_size", 100)
        set(value) {
            prefs.edit().putInt("desktop_icon_size", value.coerceIn(70, 160)).apply()
        }

    var dockIconSizePercent: Int
        get() = prefs.getInt("dock_icon_size", 100)
        set(value) {
            prefs.edit().putInt("dock_icon_size", value.coerceIn(70, 160)).apply()
        }

    var drawerIconSizePercent: Int
        get() = prefs.getInt("drawer_icon_size", 100)
        set(value) {
            prefs.edit().putInt("drawer_icon_size", value.coerceIn(70, 160)).apply()
        }

    var pageCount: Int
        get() = prefs.getInt("page_count", 2).coerceIn(1, 5)
        set(value) {
            prefs.edit().putInt("page_count", value.coerceIn(1, 5)).apply()
        }

    var defaultPage: Int
        get() = prefs.getInt("default_page", 0)
        set(value) {
            prefs.edit().putInt("default_page", value.coerceAtLeast(0)).apply()
        }

    var showDrawerButton: Boolean
        get() = prefs.getBoolean("show_drawer_button", false)
        set(value) {
            prefs.edit().putBoolean("show_drawer_button", value).apply()
        }

    /** "swipe" = open drawer with swipe-up; "icon" = placeable drawer shortcut. */
    var drawerOpenMode: String
        get() {
            val stored = prefs.getString("drawer_open_mode", null)
            if (stored == "swipe" || stored == "icon") return stored
            // Fresh installs default to placeable icon; legacy button pref → swipe
            if (!prefs.contains("drawer_open_mode") && !prefs.contains("show_drawer_button")) return "icon"
            return if (prefs.getBoolean("show_drawer_button", false)) "swipe" else "icon"
        }
        set(value) {
            val v = if (value == "icon") "icon" else "swipe"
            prefs.edit().putString("drawer_open_mode", v).apply()
            // Bottom-bar button is retired (Nova-style placeable icon)
            prefs.edit().putBoolean("show_drawer_button", false).apply()
        }

    /** One-shot: HomeActivity should open drawer on the widgets tab. */
    var pendingOpenDrawerWidgets: Boolean
        get() = prefs.getBoolean("pending_open_drawer_widgets", false)
        set(value) { prefs.edit().putBoolean("pending_open_drawer_widgets", value).apply() }


    var showDock: Boolean
        get() = prefs.getBoolean("show_dock", true)
        set(value) {
            prefs.edit().putBoolean("show_dock", value).apply()
        }

    var dockAboveDrawerButton: Boolean
        get() = prefs.getBoolean("dock_above_button", true)
        set(value) {
            prefs.edit().putBoolean("dock_above_button", value).apply()
        }

    var dockGlassBorder: Boolean
        get() = prefs.getBoolean("dock_glass", true)
        set(value) {
            prefs.edit().putBoolean("dock_glass", value).apply()
        }

    var drawerAlphabetical: Boolean
        get() = prefs.getBoolean("drawer_alpha", false)
        set(value) {
            prefs.edit().putBoolean("drawer_alpha", value).apply()
        }

    /** Nova-style auto categories in the app drawer. */
    var smartFolders: Boolean
        get() = prefs.getBoolean("smart_folders", true)
        set(value) {
            prefs.edit().putBoolean("smart_folders", value).apply()
        }

    /** One-shot: default desktop/dock layout already applied on first install. */
    var defaultLayoutSeeded: Boolean
        get() = prefs.getBoolean("default_layout_seeded", false)
        set(value) {
            prefs.edit().putBoolean("default_layout_seeded", value).apply()
        }

        var unlockAnimationsEnabled: Boolean
        get() = prefs.getBoolean("unlock_animations", true)
        set(value) {
            prefs.edit().putBoolean("unlock_animations", value).apply()
        }

    /**
     * Icon tap launch animation:
     * none | bounce | zoom | squash | spin
     */
    var iconClickAnim: String
        get() = prefs.getString("icon_click_anim", "squash") ?: "none"
        set(value) {
            prefs.edit().putString("icon_click_anim", value).apply()
        }

    var pageTransition: String
        get() {
            val v = prefs.getString("page_transition", "zoom_fade_slide") ?: "simple"
            return when (v) {
                "paper", "cylinder" -> "simple"
                else -> v
            }
        }
        set(value) {
            val v = when (value) {
                "paper", "cylinder" -> "simple"
                else -> value
            }
            prefs.edit().putString("page_transition", v).apply()
        }

    /** off | on | inverse — wallpaper parallax when changing desktop pages */
    var wallpaperScroll: String
        get() = prefs.getString("wallpaper_scroll", "on") ?: "on"
        set(value) {
            prefs.edit().putString("wallpaper_scroll", value).apply()
        }

    /** True after first-install default bundled wallpaper was applied (or skipped). */
    var defaultWallpaperApplied: Boolean
        get() = prefs.getBoolean("default_wallpaper_applied", false)
        set(value) {
            prefs.edit().putBoolean("default_wallpaper_applied", value).apply()
        }

    /** Asset path for live wallpaper, e.g. wallpapers/default.png */
    var liveWallpaperAsset: String
        get() = prefs.getString("live_wallpaper_asset", "") ?: ""
        set(value) {
            prefs.edit().putString("live_wallpaper_asset", value).apply()
        }

    /**
     * Absolute paths of up to 4 recent user-picked wallpapers (most recent first).
     * Stored as a single string joined by \u0001.
     */
    var recentWallpaperPaths: List<String>
        get() {
            val raw = prefs.getString("recent_wallpaper_paths", "") ?: ""
            if (raw.isBlank()) return emptyList()
            return raw.split('').filter { it.isNotBlank() }.take(4)
        }
        set(value) {
            val joined = value.filter { it.isNotBlank() }.take(4).joinToString("")
            prefs.edit().putString("recent_wallpaper_paths", joined).apply()
        }

    fun addRecentWallpaperPath(path: String) {
        val list = recentWallpaperPaths.toMutableList()
        list.remove(path)
        list.add(0, path)
        recentWallpaperPaths = list.take(4)
    }

    var folderScrollMode: String
        get() = prefs.getString("folder_scroll", "pages") ?: "pages"
        set(value) {
            prefs.edit().putString("folder_scroll", value).apply()
        }

    var folderColumns: Int
        get() = prefs.getInt("folder_columns", 4)
        set(value) {
            prefs.edit().putInt("folder_columns", value.coerceIn(2, 6)).apply()
        }

    var folderRows: Int
        get() = prefs.getInt("folder_rows", 4)
        set(value) {
            prefs.edit().putInt("folder_rows", value.coerceIn(2, 6)).apply()
        }

    fun getHiddenPackages(): Set<String> {
        return prefs.getStringSet("hidden_packages", emptySet()) ?: emptySet()
    }

    fun setHiddenPackages(set: Set<String>) {
        prefs.edit().putStringSet("hidden_packages", set).apply()
    }

    fun isHidden(packageName: String): Boolean {
        return getHiddenPackages().contains(packageName)
    }

    fun setHidden(packageName: String, hidden: Boolean) {
        val s = getHiddenPackages().toMutableSet()
        if (hidden) s.add(packageName) else s.remove(packageName)
        setHiddenPackages(s)
    }

    /**
     * Drawer-only refresh (hidden apps, alphabetical, groups, drawer icon size).
     * Does NOT rebuild the desktop — keeps soft resume fast.
     */
    var pendingDrawerReload: Boolean
        get() = prefs.getBoolean("pending_drawer_reload", false)
        set(value) {
            prefs.edit().putBoolean("pending_drawer_reload", value).apply()
        }

    /**
     * Full layout reload from disk (backup restore, grid, dock on/off, desktop icons).
     * Triggers homeItems/dockItems reload + renderDesktop/renderDock.
     */
    var pendingLayoutReload: Boolean
        get() = prefs.getBoolean("pending_layout_reload", false)
        set(value) {
            prefs.edit().putBoolean("pending_layout_reload", value).apply()
        }

    var skipNextDesktopFullRender: Boolean
        get() = prefs.getBoolean("skip_next_desktop_full_render", false)
        set(v) = prefs.edit().putBoolean("skip_next_desktop_full_render", v).apply()


    /** Convenience: sets both (backup restore). Prefer the specific flags. */
    var pendingHomeReload: Boolean
        get() = pendingLayoutReload || pendingDrawerReload
        set(value) {
            pendingLayoutReload = value
            pendingDrawerReload = value
        }

    fun exportSettingsJson(): JSONObject {
        return JSONObject().apply {
            put("desktopColumns", desktopColumns)
            put("desktopRows", desktopRows)
            put("gridPaddingDp", gridPaddingDp)
            put("desktopIconGapDp", desktopIconGapDp)
            put("desktopDockGapDp", desktopDockGapDp)
            put("dockIconGapDp", dockIconGapDp)
            put("desktopIconSizePercent", desktopIconSizePercent)
            put("dockIconSizePercent", dockIconSizePercent)
            put("drawerIconSizePercent", drawerIconSizePercent)
            put("pageCount", pageCount)
            put("defaultPage", defaultPage)
            put("showDrawerButton", showDrawerButton)
            put("drawerOpenMode", drawerOpenMode)
            put("showDock", showDock)
            put("dockAboveDrawerButton", dockAboveDrawerButton)
            put("dockGlassBorder", dockGlassBorder)
            put("drawerAlphabetical", drawerAlphabetical)
            put("smartFolders", smartFolders)
            put("unlockAnimationsEnabled", unlockAnimationsEnabled)
            put("iconClickAnim", iconClickAnim)
            put("wallpaperScroll", wallpaperScroll)
            put("pageTransition", pageTransition)
            put("folderScrollMode", folderScrollMode)
            put("folderColumns", folderColumns)
            put("folderRows", folderRows)
            put("hiddenPackages", JSONArray(getHiddenPackages().toList()))
            put("liveWallpaperAsset", liveWallpaperAsset)
            put("recentWallpaperPaths", JSONArray(recentWallpaperPaths))
            put("defaultWallpaperApplied", defaultWallpaperApplied)
        }
    }

    fun importSettingsJson(obj: JSONObject) {
        if (obj.has("desktopColumns")) desktopColumns = obj.getInt("desktopColumns")
        if (obj.has("desktopRows")) desktopRows = obj.getInt("desktopRows")
        if (obj.has("gridPaddingDp")) gridPaddingDp = obj.getInt("gridPaddingDp")
        if (obj.has("desktopIconGapDp")) desktopIconGapDp = obj.getInt("desktopIconGapDp")
        if (obj.has("desktopDockGapDp")) desktopDockGapDp = obj.getInt("desktopDockGapDp")
        if (obj.has("dockIconGapDp")) dockIconGapDp = obj.getInt("dockIconGapDp")
        if (obj.has("desktopIconSizePercent")) desktopIconSizePercent = obj.getInt("desktopIconSizePercent")
        if (obj.has("dockIconSizePercent")) dockIconSizePercent = obj.getInt("dockIconSizePercent")
        if (obj.has("drawerIconSizePercent")) drawerIconSizePercent = obj.getInt("drawerIconSizePercent")
        if (obj.has("pageCount")) pageCount = obj.getInt("pageCount")
        if (obj.has("defaultPage")) defaultPage = obj.getInt("defaultPage")
        if (obj.has("showDrawerButton")) showDrawerButton = obj.getBoolean("showDrawerButton")
        if (obj.has("drawerOpenMode")) drawerOpenMode = obj.getString("drawerOpenMode")
        if (obj.has("showDock")) showDock = obj.getBoolean("showDock")
        if (obj.has("dockAboveDrawerButton")) dockAboveDrawerButton = obj.getBoolean("dockAboveDrawerButton")
        if (obj.has("dockGlassBorder")) dockGlassBorder = obj.getBoolean("dockGlassBorder")
        if (obj.has("drawerAlphabetical")) drawerAlphabetical = obj.getBoolean("drawerAlphabetical")
        if (obj.has("smartFolders")) smartFolders = obj.getBoolean("smartFolders")
        if (obj.has("unlockAnimationsEnabled")) unlockAnimationsEnabled = obj.getBoolean("unlockAnimationsEnabled")
        if (obj.has("iconClickAnim")) iconClickAnim = obj.getString("iconClickAnim")
        if (obj.has("pageTransition")) pageTransition = obj.getString("pageTransition")
        if (obj.has("folderScrollMode")) folderScrollMode = obj.getString("folderScrollMode")
        if (obj.has("folderColumns")) folderColumns = obj.getInt("folderColumns")
        if (obj.has("folderRows")) folderRows = obj.getInt("folderRows")
        if (obj.has("hiddenPackages")) {
            val arr = obj.getJSONArray("hiddenPackages")
            val set = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                set.add(arr.getString(i))
            }
            setHiddenPackages(set)
        }
        if (obj.has("wallpaperScroll")) wallpaperScroll = obj.getString("wallpaperScroll")
        if (obj.has("liveWallpaperAsset")) liveWallpaperAsset = obj.getString("liveWallpaperAsset")
        if (obj.has("recentWallpaperPaths")) {
            val arr = obj.getJSONArray("recentWallpaperPaths")
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            recentWallpaperPaths = list
        }
        if (obj.has("defaultWallpaperApplied")) defaultWallpaperApplied = obj.getBoolean("defaultWallpaperApplied")
        // Always force HomeActivity to pick up restored layout/settings
        pendingHomeReload = true
    }

    // ── Unread notification badges (Nova-style "Distintivos de no leídos") ──

    var badgesEnabled: Boolean
        get() = prefs.getBoolean("badges_enabled", false)
        set(value) { prefs.edit().putBoolean("badges_enabled", value).apply() }

    /** dots | numeric */
    var badgeStyle: String
        get() = prefs.getString("badge_style", "numeric") ?: "numeric"
        set(value) { prefs.edit().putString("badge_style", value).apply() }

    /** large | medium | small */
    var badgeSize: String
        get() = prefs.getString("badge_size", "small") ?: "small"
        set(value) { prefs.edit().putString("badge_size", value).apply() }

    /** 0=top-left 1=top-right 2=bottom-left 3=bottom-right */
    var badgePosition: Int
        get() = prefs.getInt("badge_position", 1)
        set(value) { prefs.edit().putInt("badge_position", value).apply() }

    var badgeCornerRadius: Int
        get() = prefs.getInt("badge_corner_radius", 50)
        set(value) { prefs.edit().putInt("badge_corner_radius", value.coerceIn(0, 50)).apply() }

    var badgeStroke: Boolean
        get() = prefs.getBoolean("badge_stroke", true)
        set(value) { prefs.edit().putBoolean("badge_stroke", value).apply() }

    var badgeColor: Int
        get() = prefs.getInt("badge_color", 0xFFE53935.toInt())
        set(value) { prefs.edit().putInt("badge_color", value).apply() }

    var badgeTextColor: Int
        get() = prefs.getInt("badge_text_color", 0xFFFFFFFF.toInt())
        set(value) { prefs.edit().putInt("badge_text_color", value).apply() }

    var badgeStrokeColor: Int
        get() = prefs.getInt("badge_stroke_color", 0xFFFFFFFF.toInt())
        set(value) { prefs.edit().putInt("badge_stroke_color", value).apply() }
}
