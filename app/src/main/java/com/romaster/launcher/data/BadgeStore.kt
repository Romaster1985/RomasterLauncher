package com.romaster.launcher.data

import android.content.Context
import android.content.Intent
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory unread notification counts per package, fed by [com.romaster.launcher.ui.RomasterNotificationListener].
 */
object BadgeStore {
    const val ACTION_BADGES_CHANGED = "com.romaster.launcher.ACTION_BADGES_CHANGED"

    private val counts = ConcurrentHashMap<String, Int>()

    fun get(packageName: String): Int = counts[packageName] ?: 0

    fun snapshot(): Map<String, Int> = HashMap(counts)

    fun setAll(map: Map<String, Int>) {
        counts.clear()
        for ((k, v) in map) {
            if (v > 0) counts[k] = v
        }
    }

    fun clear() {
        counts.clear()
    }

    fun notifyChanged(context: Context) {
        try {
            context.sendBroadcast(Intent(ACTION_BADGES_CHANGED).setPackage(context.packageName))
        } catch (_: Exception) {}
    }
}
