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
