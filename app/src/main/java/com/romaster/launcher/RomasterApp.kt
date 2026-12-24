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

package com.romaster.launcher

import android.app.Application
import com.romaster.launcher.data.AppRepository
import com.romaster.launcher.data.HomeLayoutRepository
import com.romaster.launcher.data.IconCache
import com.romaster.launcher.data.IconPackManager
import com.romaster.launcher.data.ReactionGlobalsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RomasterApp : Application() {

    lateinit var appRepository: AppRepository
        private set

    lateinit var iconPackManager: IconPackManager
        private set

    lateinit var homeLayoutRepository: HomeLayoutRepository
        private set

    lateinit var iconCache: IconCache
        private set

    /** Process-scoped scope — survives Activity recreation while the process lives. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        iconCache = IconCache(this)
        iconPackManager = IconPackManager(this)
        appRepository = AppRepository(this)
        homeLayoutRepository = HomeLayoutRepository(this)
        // Cross-app Global bool bridge with LiveWall Engine (Documents + broadcast)
        try {
            ReactionGlobalsStore.ensureBridgeRegistered(this)
        } catch (_: Exception) {
        }
        // Warm the app list + icons as soon as the process starts so HomeActivity
        // can paint without waiting on PackageManager on first (or cold) resume.
        appScope.launch {
            try {
                homeLayoutRepository.loadItems()
            } catch (_: Exception) {
            }
            try {
                appRepository.loadApps(force = false)
            } catch (_: Exception) {
            }
            try {
                ReactionGlobalsStore.syncFromShared(this@RomasterApp, notify = false)
            } catch (_: Exception) {
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::iconCache.isInitialized) return
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                iconCache.clear()
            }
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                iconCache.trimHard()
            }
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                iconCache.trimLight()
            }
        }
    }
}
