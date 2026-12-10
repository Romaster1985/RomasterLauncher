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
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Log
import org.xmlpull.v1.XmlPullParser

class IconPackManager(private val context: Context) {

    private fun iconCache(): IconCache? =
        (context.applicationContext as? com.romaster.launcher.RomasterApp)?.iconCache

    private val prefs = context.getSharedPreferences("romaster_icons", Context.MODE_PRIVATE)
    private val pm = context.packageManager

    private var currentPackPackage: String? = null
    private var packResources: Resources? = null
    private val componentToDrawable = mutableMapOf<String, String>()

    companion object {
        private const val TAG = "IconPackManager"
        private const val PREF_CURRENT_PACK = "current_icon_pack"

        private val THEME_ACTIONS = listOf(
            "com.novalauncher.THEME",
            "org.adw.launcher.THEMES",
            "com.gau.go.launcherex.theme",
            "com.dlto.atom.launcher.THEME",
            "ginlemon.smartlauncher.THEMES",
            "com.anddoes.launcher.THEME",
            "com.tsf.shell.themes"
        )
    }

    init {
        currentPackPackage = prefs.getString(PREF_CURRENT_PACK, null)
        if (!currentPackPackage.isNullOrBlank()) {
            loadPack(currentPackPackage!!)
        }
    }

    fun getAvailableIconPacks(): List<IconPackInfo> {
        val packs = mutableListOf<IconPackInfo>()
        val seen = mutableSetOf<String>()

        for (action in THEME_ACTIONS) {
            val intent = Intent(action)
            val resolveInfos: List<ResolveInfo> = try {
                pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            } catch (e: Exception) {
                emptyList()
            }
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (seen.add(pkg)) {
                    val label = ri.loadLabel(pm)?.toString() ?: pkg
                    val icon = try { ri.loadIcon(pm) } catch (e: Exception) { null }
                    packs.add(IconPackInfo(pkg, label, icon))
                }
            }
        }
        // Also try packages that declare appfilter in their resources (common pattern)
        return packs.sortedBy { it.name.lowercase() }
    }

    fun setIconPack(packageName: String?) {
        currentPackPackage = packageName
        prefs.edit().putString(PREF_CURRENT_PACK, packageName).apply()
        componentToDrawable.clear()
        packResources = null
        // Full icon cache wipe so scaled defaults cannot stick after a pack switch
        try { iconCache()?.clear() } catch (_: Exception) {}
        if (!packageName.isNullOrBlank()) {
            loadPack(packageName)
        }
        Log.i(TAG, "Icon pack set to: $packageName, mappings=${componentToDrawable.size}")
    }

    fun getCurrentPackPackage(): String? = currentPackPackage

    fun getIcon(packageName: String, activityName: String, defaultIcon: Drawable?): Drawable? {
        if (currentPackPackage.isNullOrBlank() || packResources == null) {
            return defaultIcon
        }

        val cacheKey = "pack:$currentPackPackage:$packageName/$activityName"
        iconCache()?.get(cacheKey)?.let { return it }

        val key = "$packageName/$activityName"
        val drawableName = componentToDrawable[key]
            ?: componentToDrawable["ComponentInfo{$packageName/$activityName}"]
            ?: componentToDrawable[packageName]

        if (drawableName != null) {
            val name = drawableName
                .substringAfterLast('/')
                .removePrefix("@drawable/")
                .removePrefix("drawable/")
                .trim()
            try {
                val resId = packResources!!.getIdentifier(name, "drawable", currentPackPackage)
                if (resId != 0) {
                    val d = packResources!!.getDrawable(resId, null)
                    if (d != null) {
                        iconCache()?.put(cacheKey, d)
                        return d
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load $name from $currentPackPackage", e)
            }
        }
        return defaultIcon
    }

    private fun loadPack(packPackage: String) {
        try {
            packResources = pm.getResourcesForApplication(packPackage)
            val possibleFilters = listOf("appfilter", "app_filter", "theme_appfilter", "icon_pack")
            for (name in possibleFilters) {
                val id = packResources!!.getIdentifier(name, "xml", packPackage)
                if (id != 0) {
                    parseAppFilter(packResources!!.getXml(id))
                    Log.i(TAG, "Loaded icon pack $packPackage with ${componentToDrawable.size} mappings from $name")
                    return
                }
            }
            // Try assets
            try {
                val assetManager = packResources!!.assets
                val candidates = mutableListOf<String>()
                fun listDeep(prefix: String) {
                    val names = try { assetManager.list(prefix) } catch (_: Exception) { null } ?: return
                    for (n in names) {
                        val path = if (prefix.isEmpty()) n else "$prefix/$n"
                        if (n.endsWith(".xml", ignoreCase = true) &&
                            n.contains("appfilter", ignoreCase = true)
                        ) {
                            candidates.add(path)
                        } else if (!n.contains('.')) {
                            listDeep(path)
                        }
                    }
                }
                listDeep("")
                for (f in candidates) {
                    try {
                        assetManager.open(f).use { stream ->
                            val parser = android.util.Xml.newPullParser()
                            parser.setInput(stream, "UTF-8")
                            parseAppFilter(parser)
                        }
                        if (componentToDrawable.isNotEmpty()) {
                            Log.i(TAG, "Loaded icon pack $packPackage from assets/$f with ${componentToDrawable.size} mappings")
                            return
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed assets/$f", e)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "No appfilter in assets of $packPackage")
            }
            Log.w(TAG, "No appfilter.xml found in pack $packPackage")
        } catch (e: Exception) {
            Log.e(TAG, "Error loading icon pack $packPackage", e)
            currentPackPackage = null
            packResources = null
        }
    }

    private fun parseAppFilter(parser: XmlPullParser) {
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val tag = parser.name
                    if (tag == "item" || tag == "icon") {
                        val component = parser.getAttributeValue(null, "component")
                            ?: parser.getAttributeValue(null, "componentInfo")
                        val drawable = parser.getAttributeValue(null, "drawable")
                            ?: parser.getAttributeValue(null, "icon")
                        if (component != null && drawable != null) {
                            val cleaned = component
                                .removePrefix("ComponentInfo{")
                                .removeSuffix("}")
                                .trim()
                            componentToDrawable[cleaned] = drawable
                            // Also store by package only as fallback
                            val pkg = cleaned.substringBefore("/")
                            if (pkg.isNotBlank() && !componentToDrawable.containsKey(pkg)) {
                                componentToDrawable[pkg] = drawable
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing appfilter", e)
        }
    }
}
