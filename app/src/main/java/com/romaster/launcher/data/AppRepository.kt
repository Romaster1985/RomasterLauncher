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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * App list + icons.
 *
 * Cold start is two-phase (Nova/Lawnchair style):
 *  1) Resolve launcher activities + **default** system icons (fast) → publish
 *  2) Resolve icon-pack icons **in parallel** on IO → publish again
 *
 * UI should paint after phase 1 and refresh when phase 2 completes.
 */
class AppRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val iconPackManager: IconPackManager
        get() = (context.applicationContext as com.romaster.launcher.RomasterApp).iconPackManager

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val loadMutex = Mutex()
    @Volatile private var needsRefresh = false
    /** Packages that changed since last drawer/UI consume — incremental, not full rescan. */
    private val dirtyPackages = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Packages fully uninstalled (not update/replace) since last consume. */
    private val removedPackages = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Optional main-thread callback so Home can purge layout without waiting for onResume. */
    @Volatile private var packageUiListener: PackageUiListener? = null

    fun interface PackageUiListener {
        fun onPackageDelta(packageName: String, removed: Boolean)
    }

    fun setPackageUiListener(listener: PackageUiListener?) {
        packageUiListener = listener
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            // Prefer incremental update for a single package. Full force-reload only
            // if we cannot extract the package name (rare).
            val pkg = intent.data?.schemeSpecificPart
            val action = intent.action ?: return
            val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
            // Skip the intermediate REMOVED that precedes REPLACED — handle on ADDED/REPLACED.
            if (action == Intent.ACTION_PACKAGE_REMOVED && replacing) return

            val app = context.applicationContext as? com.romaster.launcher.RomasterApp
            val scope = app?.appScope
            if (pkg.isNullOrBlank()) {
                needsRefresh = true
                scope?.launch {
                    try { loadApps(force = true) } catch (_: Exception) {}
                } ?: Thread {
                    try {
                        kotlinx.coroutines.runBlocking { loadApps(force = true) }
                    } catch (_: Exception) {}
                }.start()
                return
            }
            dirtyPackages.add(pkg)
            needsRefresh = true
            if (scope != null) {
                scope.launch {
                    try { applyPackageDelta(pkg, action) } catch (_: Exception) {
                        try { loadApps(force = true) } catch (_: Exception) {}
                    }
                }
            } else {
                Thread {
                    try {
                        kotlinx.coroutines.runBlocking { applyPackageDelta(pkg, action) }
                    } catch (_: Exception) {
                        try {
                            kotlinx.coroutines.runBlocking { loadApps(force = true) }
                        } catch (_: Exception) {}
                    }
                }.start()
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(packageReceiver, filter)
        }
    }

    /** Packages touched since last [consumeDirtyPackages] (install / uninstall / update). */
    fun consumeDirtyPackages(): Set<String> {
        val out = dirtyPackages.toSet()
        dirtyPackages.clear()
        return out
    }

    fun consumeRemovedPackages(): Set<String> {
        val out = removedPackages.toSet()
        removedPackages.clear()
        return out
    }

    /**
     * Incremental list update for one package — avoids full PM scan + full icon-cache wipe.
     * Falls back to full [loadApps] if the list was empty (cold).
     */
    suspend fun applyPackageDelta(packageName: String, action: String) {
        if (packageName.isBlank()) return
        if (_apps.value.isEmpty()) {
            loadApps(force = true)
            return
        }
        loadMutex.withLock {
            try {
                (context.applicationContext as? com.romaster.launcher.RomasterApp)
                    ?.iconCache?.removePackage(packageName)
            } catch (_: Exception) {}

            val current = _apps.value.toMutableList()
            // Always drop previous activities for this package first
            current.removeAll { it.packageName == packageName }

            val isRemoval = action == Intent.ACTION_PACKAGE_REMOVED
            if (!isRemoval) {
                val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setPackage(packageName)
                }
                val resolveInfos: List<ResolveInfo> = try {
                    pm.queryIntentActivities(mainIntent, 0)
                } catch (_: Exception) {
                    emptyList()
                }
                for (ri in resolveInfos) {
                    val activityInfo = ri.activityInfo ?: continue
                    val activityName = activityInfo.name
                    if (packageName == context.packageName) continue
                    val label = try {
                        ri.loadLabel(pm)?.toString() ?: packageName
                    } catch (_: Exception) {
                        packageName
                    }
                    val cacheKey = "default:$packageName/$activityName"
                    val defaultIcon = try {
                        ri.loadIcon(pm)?.also { d ->
                            try {
                                (context.applicationContext as? com.romaster.launcher.RomasterApp)
                                    ?.iconCache?.put(cacheKey, d)
                            } catch (_: Exception) {}
                        }
                    } catch (_: Exception) {
                        null
                    }
                    val packed = try {
                        iconPackManager.getIcon(packageName, activityName, defaultIcon)
                    } catch (_: Exception) {
                        defaultIcon
                    }
                    val isSystem = try {
                        (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    } catch (_: Exception) {
                        false
                    }
                    current.add(
                        AppInfo(
                            packageName = packageName,
                            activityName = activityName,
                            label = label,
                            icon = packed ?: defaultIcon,
                            isSystemApp = isSystem
                        )
                    )
                }
            }
            current.sortBy { it.label.lowercase() }
            _apps.value = current
        }
        val removed = action == Intent.ACTION_PACKAGE_REMOVED
        if (removed) {
            removedPackages.add(packageName)
        }
        needsRefresh = true
        try {
            com.romaster.launcher.ui.WidgetPickerSheet.invalidateProviderCache()
        } catch (_: Exception) {}
        val listener = packageUiListener
        if (listener != null) {
            try {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    try {
                        listener.onPackageDelta(packageName, removed)
                    } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }
    }

    fun consumeNeedsRefresh(): Boolean {
        val v = needsRefresh
        needsRefresh = false
        return v
    }

    fun forceRefresh() {
        // Keep showing the previous list until loadApps finishes (no gray-icon flash)
        needsRefresh = true
    }

    fun getCachedApps(): List<AppInfo> = _apps.value

    /**
     * @param force rebuild even if cache is warm
     * @param onPartial invoked on Main-caller coroutine context after phase 1 (default icons)
     *                  and again after phase 2 (icon pack). Safe to paint UI from here.
     */
    suspend fun loadApps(
        force: Boolean = false,
        onPartial: (suspend (List<AppInfo>) -> Unit)? = null
    ): List<AppInfo> {
        val must = force || needsRefresh
        if (!must && _apps.value.isNotEmpty()) {
            val cached = _apps.value
            onPartial?.invoke(cached)
            return cached
        }
        needsRefresh = false
        return refreshApps(must, onPartial)
    }

    private suspend fun refreshApps(
        force: Boolean,
        onPartial: (suspend (List<AppInfo>) -> Unit)?
    ): List<AppInfo> {
        // Fast path without holding work for long
        if (!force && _apps.value.isNotEmpty()) {
            val cached = _apps.value
            onPartial?.invoke(cached)
            return cached
        }

        loadMutex.lock()
        val fast: List<AppInfo>
        try {
            if (!force && _apps.value.isNotEmpty()) {
                fast = _apps.value
            } else {
                // New full scan — drop stale scaled bitmaps from previous pack
                try {
                    (context.applicationContext as? com.romaster.launcher.RomasterApp)
                        ?.iconCache?.clear()
                } catch (_: Exception) {}
                // ── Phase 1: package list + default icons only ──
                fast = withContext(Dispatchers.IO) {
                    val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                    }
                    val resolveInfos: List<ResolveInfo> = try {
                        pm.queryIntentActivities(mainIntent, 0)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val apps = ArrayList<AppInfo>(resolveInfos.size)
                    for (ri in resolveInfos) {
                        val activityInfo = ri.activityInfo ?: continue
                        val packageName = activityInfo.packageName
                        val activityName = activityInfo.name
                        if (packageName == context.packageName) continue
                        val label = try {
                            ri.loadLabel(pm)?.toString() ?: packageName
                        } catch (_: Exception) {
                            packageName
                        }
                        val cacheKey = "default:$packageName/$activityName"
                        val cachedIcon = try {
                            (context.applicationContext as? com.romaster.launcher.RomasterApp)
                                ?.iconCache?.get(cacheKey)
                        } catch (_: Exception) { null }
                        val defaultIcon = cachedIcon ?: try {
                            ri.loadIcon(pm)?.also { d ->
                                try {
                                    (context.applicationContext as? com.romaster.launcher.RomasterApp)
                                        ?.iconCache?.put(cacheKey, d)
                                } catch (_: Exception) {}
                            }
                        } catch (_: Exception) {
                            null
                        }
                        val isSystem = try {
                            (activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        } catch (_: Exception) {
                            false
                        }
                        apps.add(
                            AppInfo(
                                packageName = packageName,
                                activityName = activityName,
                                label = label,
                                icon = defaultIcon,
                                isSystemApp = isSystem
                            )
                        )
                    }
                    apps.sortBy { it.label.lowercase() }
                    apps
                }
                _apps.value = fast
            }
        } finally {
            loadMutex.unlock()
        }
        onPartial?.invoke(fast)

        // ── Phase 2: icon-pack in parallel (outside lock so UI can run) ──
        val enriched = withContext(Dispatchers.IO) {
            coroutineScope {
                val chunks = fast.chunked(24)
                val result = ArrayList<AppInfo>(fast.size)
                for (chunk in chunks) {
                    val part = chunk.map { app ->
                        async(Dispatchers.IO) {
                            try {
                                val packed = iconPackManager.getIcon(
                                    app.packageName,
                                    app.activityName,
                                    app.icon
                                )
                                if (packed != null && packed !== app.icon) {
                                    app.copy(icon = packed)
                                } else {
                                    app
                                }
                            } catch (_: Exception) {
                                app
                            }
                        }
                    }.awaitAll()
                    result.addAll(part)
                }
                result
            }
        }
        _apps.value = enriched
        onPartial?.invoke(enriched)
        return enriched
    }

    fun launchApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setClassName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        context.startActivity(intent)
    }
}
