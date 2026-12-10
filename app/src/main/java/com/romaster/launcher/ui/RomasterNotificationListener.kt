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

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.romaster.launcher.data.BadgeStore
import com.romaster.launcher.data.LauncherPrefs

/**
 * Collects active notification counts per package for unread badges.
 * User must enable the service in system Notification access settings.
 */
class RomasterNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refresh()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refresh()
    }

    private fun refresh() {
        try {
            val prefs = LauncherPrefs(this)
            if (!prefs.badgesEnabled) {
                BadgeStore.clear()
                BadgeStore.notifyChanged(this)
                return
            }
            val active = try { activeNotifications } catch (_: Exception) { null } ?: return
            val map = HashMap<String, Int>()
            for (n in active) {
                if (n == null) continue
                if (n.isOngoing) continue
                // Group summary / clearable heuristics: count each posted notification
                val pkg = n.packageName ?: continue
                if (pkg == packageName) continue
                map[pkg] = (map[pkg] ?: 0) + 1
            }
            BadgeStore.setAll(map)
            BadgeStore.notifyChanged(this)
        } catch (_: Exception) {}
    }
}
