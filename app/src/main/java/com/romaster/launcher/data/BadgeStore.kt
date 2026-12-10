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
