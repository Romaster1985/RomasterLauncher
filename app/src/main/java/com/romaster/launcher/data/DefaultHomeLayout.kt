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

    // Stock dialers only — never 3rd-party (Truecaller/Telegram/WhatsApp)
    private val PHONE_PKGS = listOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.contacts",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.miui.contacts",
        "com.android.incallui",
        "com.huawei.contacts",
        "com.sonymobile.android.dialer",
        "com.oneplus.dialer",
        "com.coloros.dialer",
        "com.oppo.contacts",
        "com.vivo.contacts",
        "com.motorola.contacts",
        "com.asus.contacts"
    )
    // Stock SMS only — never Telegram/WhatsApp/FB Messenger
    private val MESSAGES_PKGS = listOf(
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.samsung.android.messaging",
        "com.android.messaging",
        "com.google.android.apps.dynamite", // not preferred but not TG
        "com.miui.mms",
        "com.huawei.message",
        "com.sonymobile.android.messaging",
        "com.oneplus.mms",
        "com.coloros.mms",
        "com.android.mms.service",
        "com.motorola.messaging",
        "com.asus.message"
    )
    private val MESSAGES_EXCLUDE = setOf(
        "org.telegram.messenger", "org.telegram.messenger.web",
        "org.thunderdog.challegram", "com.whatsapp", "com.whatsapp.w4b",
        "com.facebook.orca", "com.facebook.mlite", "com.viber.voip",
        "com.discord", "com.skype.raider", "jp.naver.line.android",
        "com.snapchat.android", "com.instagram.android"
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

    fun build(context: android.content.Context, allApps: List<AppInfo>): List<HomeItem> {
        val items = mutableListOf<HomeItem>()
        val usedKeys = mutableSetOf<String>()

        fun takeByPackages(pkgs: List<String>): AppInfo? {
            for (pkg in pkgs) {
                val app = allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }
                if (app != null) {
                    usedKeys += app.uniqueId
                    return app
                }
            }
            return null
        }

        fun takeByLabelHints(hints: List<String>): AppInfo? {
            val hl = hints.map { it.lowercase() }
            val app = allApps.firstOrNull { a ->
                a.uniqueId !in usedKeys && hl.any { h -> a.label.lowercase().contains(h) }
            }
            if (app != null) {
                usedKeys += app.uniqueId
                return app
            }
            return null
        }


        /** Prefer the system default dialer / contacts app among launcher activities. */
        fun resolvePhone(): AppInfo? {
            // 1) Default dialer activity via ACTION_DIAL
            try {
                val dial = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                    data = android.net.Uri.parse("tel:")
                }
                val ri = context.packageManager.resolveActivity(dial, 0)
                val pkg = ri?.activityInfo?.packageName
                val act = ri?.activityInfo?.name
                if (pkg != null) {
                    allApps.find { it.packageName == pkg && (act == null || it.activityName == act) && it.uniqueId !in usedKeys }?.let {
                        usedKeys += it.uniqueId
                        return it
                    }
                    allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }?.let {
                        usedKeys += it.uniqueId
                        return it
                    }
                }
            } catch (_: Exception) {}
            // 2) TelecomManager default dialer package (API 23+)
            try {
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    val tm = context.getSystemService(android.content.Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
                    val pkg = tm?.defaultDialerPackage
                    if (!pkg.isNullOrBlank()) {
                        allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }?.let {
                            usedKeys += it.uniqueId
                            return it
                        }
                    }
                }
            } catch (_: Exception) {}
            // 3) Known stock packages only
            return takeByPackages(PHONE_PKGS)
                ?: takeByLabelHints(listOf("teléfono", "telefono", "phone", "dialer", "llamadas"))
        }

        fun resolveMessages(): AppInfo? {
            try {
                val sms = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                    data = android.net.Uri.parse("smsto:")
                }
                val ri = context.packageManager.resolveActivity(sms, 0)
                val pkg = ri?.activityInfo?.packageName
                val act = ri?.activityInfo?.name
                if (pkg != null && pkg !in MESSAGES_EXCLUDE) {
                    allApps.find { it.packageName == pkg && (act == null || it.activityName == act) && it.uniqueId !in usedKeys }?.let {
                        usedKeys += it.uniqueId
                        return it
                    }
                    allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }?.let {
                        usedKeys += it.uniqueId
                        return it
                    }
                }
            } catch (_: Exception) {}
            // RoleManager default SMS (API 29+)
            try {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val rm = context.getSystemService(android.app.role.RoleManager::class.java)
                    if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_SMS)) {
                        // getDefaultSmsPackage via Telephony.Sms
                        val pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(context)
                        if (!pkg.isNullOrBlank() && pkg !in MESSAGES_EXCLUDE) {
                            allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }?.let {
                                usedKeys += it.uniqueId
                                return it
                            }
                        }
                    }
                } else {
                    val pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(context)
                    if (!pkg.isNullOrBlank() && pkg !in MESSAGES_EXCLUDE) {
                        allApps.find { it.packageName == pkg && it.uniqueId !in usedKeys }?.let {
                            usedKeys += it.uniqueId
                            return it
                        }
                    }
                }
            } catch (_: Exception) {}
            return takeByPackages(MESSAGES_PKGS.filter { it !in MESSAGES_EXCLUDE })
                ?: takeByLabelHints(listOf("mensajes", "messages", "messaging", "sms", "mensaje"))
                    ?.takeIf { it.packageName !in MESSAGES_EXCLUDE }
        }

        // ── Google folder (page 0, bottom-left) ─────────────────────────────
        // Reserve dock essentials first so the Google folder cannot swallow them
        val reservedPhone = resolvePhone()
        val reservedMessages = resolveMessages()

        val googleMembers = allApps
            .filter { app ->
                val p = app.packageName
                GOOGLE_PKG_PREFIXES.any { p.startsWith(it) } &&
                    p !in GOOGLE_FOLDER_EXCLUDE &&
                    p !in PHONE_PKGS &&
                    p !in MESSAGES_PKGS &&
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

        // Clock widget (page 0, top) — 5×2 matches the widget picker default
        items += HomeItem(
            id = "clock_" + UUID.randomUUID().toString().take(8),
            packageName = "com.romaster.launcher",
            activityName = "ClockWidget",
            label = "Reloj",
            screen = 0,
            cellX = 0,
            cellY = 0,
            spanX = 5,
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
        addDock(reservedPhone)
        addDock(reservedMessages)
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
