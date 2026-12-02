package com.romaster.launcher.data

import java.util.UUID

/**
 * Builds the first-install desktop + dock layout from currently installed apps.
 */
object DefaultHomeLayout {

    private val GOOGLE_PKG_PREFIXES = listOf(
        "com.google.android."
    )

    /** Packages that look Google-related but should stay out of the Google folder. */
    private val GOOGLE_FOLDER_EXCLUDE = setOf(
        "com.google.android.apps.photos", // placed as standalone shortcut on page 0
        "com.google.android.googlequicksearchbox", // often the search bar / not needed loose
        "com.android.vending", // Play Store — leave in drawer
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.ext.services"
    )

    private val PHONE_PKGS = listOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.android.phone"
    )
    private val MESSAGES_PKGS = listOf(
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.samsung.android.messaging",
        "com.android.messaging"
    )
    private val CAMERA_PKGS = listOf(
        "com.motorola.camera3",
        "com.motorola.camera",
        "com.android.camera2",
        "com.android.camera",
        "com.google.android.GoogleCamera",
        "com.sec.android.app.camera",
        "org.codeaurora.snapcam"
    )
    private val CHROME_PKGS = listOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "org.mozilla.firefox"
    )
    private val PHOTOS_PKGS = listOf(
        "com.google.android.apps.photos",
        "com.sec.android.gallery3d",
        "com.android.gallery3d",
        "com.google.android.apps.photosgo"
    )
    private val SETTINGS_PKGS = listOf(
        "com.android.settings"
    )

    fun build(allApps: List<AppInfo>): List<HomeItem> {
        val items = mutableListOf<HomeItem>()
        val usedKeys = mutableSetOf<String>()

        fun takeByPackages(pkgs: List<String>): AppInfo? {
            for (pkg in pkgs) {
                val app = allApps.find { it.packageName == pkg && "${it.packageName}/${it.activityName}" !in usedKeys }
                if (app != null) {
                    usedKeys += app.uniqueId
                    return app
                }
            }
            // Fallback: any activity under package
            for (pkg in pkgs) {
                val app = allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }
                if (app != null) {
                    usedKeys += app.uniqueId
                    return app
                }
            }
            return null
        }

        // ── Google folder (page 0, bottom-left) ─────────────────────────────
        val googleMembers = allApps
            .filter { app ->
                val p = app.packageName
                GOOGLE_PKG_PREFIXES.any { p.startsWith(it) } &&
                    p !in GOOGLE_FOLDER_EXCLUDE &&
                    app.uniqueId !in usedKeys &&
                    // Skip pure services / no UI if label is empty
                    app.label.isNotBlank()
            }
            .distinctBy { it.packageName } // one entry per package
            .sortedBy { it.label.lowercase() }

        if (googleMembers.isNotEmpty()) {
            googleMembers.forEach { usedKeys += it.uniqueId }
            items += HomeItem(
                id = UUID.randomUUID().toString(),
                label = "Google",
                screen = 0,
                cellX = 0,
                cellY = 5,
                isFolder = true,
                folderName = "Google",
                folderMembers = googleMembers.map {
                    FolderMember(it.packageName, it.activityName, it.label)
                }.toMutableList()
            )
        }

        // Photos (page 0, bottom-right)
        takeByPackages(PHOTOS_PKGS)?.let { app ->
            items += HomeItem(
                id = UUID.randomUUID().toString(),
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                screen = 0,
                cellX = 4,
                cellY = 5
            )
        }

        // Clock widget (page 0, top center-ish) — 4×2 own widget
        items += HomeItem(
            id = "clock_" + UUID.randomUUID().toString().take(8),
            packageName = "com.romaster.launcher",
            activityName = "ClockWidget",
            label = "Reloj",
            screen = 0,
            cellX = 0,
            cellY = 0,
            spanX = 4,
            spanY = 2,
            isClockWidget = true
        )

        // Settings (page 1, bottom-right)
        takeByPackages(SETTINGS_PKGS)?.let { app ->
            items += HomeItem(
                id = UUID.randomUUID().toString(),
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                screen = 1,
                cellX = 4,
                cellY = 5
            )
        }

        // ── Dock: Phone | Messages | Drawer | Camera | Chrome ───────────────
        var dockX = 0
        fun addDock(app: AppInfo?) {
            if (app == null) return
            items += HomeItem(
                id = UUID.randomUUID().toString(),
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                screen = 0,
                cellX = dockX,
                cellY = 0,
                isDock = true
            )
            dockX++
        }
        addDock(takeByPackages(PHONE_PKGS))
        addDock(takeByPackages(MESSAGES_PKGS))
        // Drawer shortcut in the middle
        items += HomeItem(
            id = "drawer_" + UUID.randomUUID().toString().take(8),
            packageName = "com.romaster.launcher.drawer",
            activityName = "DrawerShortcut",
            label = "Cajón",
            screen = 0,
            cellX = dockX++,
            cellY = 0,
            isDock = true,
            isDrawerShortcut = true,
            drawerClickAnim = "spin"
        )
        addDock(takeByPackages(CAMERA_PKGS))
        addDock(takeByPackages(CHROME_PKGS))

        return items
    }
}
