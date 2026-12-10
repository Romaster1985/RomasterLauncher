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
import java.util.UUID

data class DrawerGroup(
    val id: String,
    var name: String,
    val members: MutableList<FolderMember> = mutableListOf(),
    var enabled: Boolean = true,
    /**
     * Non-null for Smart Folders: stable category id (e.g. "finance").
     * Display [name] can be renamed by the user; categorization still uses this id.
     */
    var smartCategory: String? = null
) {
    val isSmart: Boolean get() = !smartCategory.isNullOrBlank()
}

class DrawerGroupStore(context: Context) {
    private val prefs = context.getSharedPreferences("romaster_drawer_groups", Context.MODE_PRIVATE)

    fun load(): MutableList<DrawerGroup> {
        val raw = prefs.getString("groups_json", null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<DrawerGroup>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val members = mutableListOf<FolderMember>()
                val mArr = o.optJSONArray("members") ?: JSONArray()
                for (j in 0 until mArr.length()) {
                    val m = mArr.getJSONObject(j)
                    members.add(
                        FolderMember(
                            packageName = m.getString("packageName"),
                            activityName = m.getString("activityName"),
                            label = m.optString("label", m.getString("packageName"))
                        )
                    )
                }
                val id = o.getString("id")
                val smart = o.optString("smartCategory", "").ifBlank {
                    // Migrate legacy virtual smart: ids if ever persisted
                    if (id.startsWith("smart:")) id.removePrefix("smart:") else ""
                }.ifBlank { null }
                out.add(
                    DrawerGroup(
                        id = id,
                        name = o.optString("name", "Grupo"),
                        members = members,
                        enabled = o.optBoolean("enabled", true),
                        smartCategory = smart
                    )
                )
            }
            out
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun save(groups: List<DrawerGroup>) {
        val arr = JSONArray()
        for (g in groups) {
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("enabled", g.enabled)
                put("smartCategory", g.smartCategory ?: "")
                put("members", JSONArray().apply {
                    for (m in g.members) {
                        put(JSONObject().apply {
                            put("packageName", m.packageName)
                            put("activityName", m.activityName)
                            put("label", m.label)
                        })
                    }
                })
            })
        }
        prefs.edit().putString("groups_json", arr.toString()).apply()
    }

    fun newGroup(name: String = "Nuevo grupo"): DrawerGroup {
        return DrawerGroup(id = UUID.randomUUID().toString(), name = name)
    }

    /**
     * Apps the user explicitly removed from Smart Folders ("package/activity").
     * [SmartFolders.syncToStore] must not auto-re-add these.
     */
    fun loadSmartExclusions(): MutableSet<String> {
        val raw = prefs.getString("smart_exclusions", null) ?: return mutableSetOf()
        return try {
            val arr = JSONArray(raw)
            val out = mutableSetOf<String>()
            for (i in 0 until arr.length()) out.add(arr.getString(i))
            out
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    fun saveSmartExclusions(keys: Set<String>) {
        val arr = JSONArray()
        keys.forEach { arr.put(it) }
        prefs.edit().putString("smart_exclusions", arr.toString()).apply()
    }

    fun addSmartExclusion(packageName: String, activityName: String) {
        val keys = loadSmartExclusions()
        keys.add("$packageName/$activityName")
        saveSmartExclusions(keys)
    }

    fun removeSmartExclusion(packageName: String, activityName: String) {
        val keys = loadSmartExclusions()
        if (keys.remove("$packageName/$activityName")) saveSmartExclusions(keys)
    }

    /**
     * Diff previous vs new member keys ("pkg/act").
     * Removed keys are excluded from smart auto-fill; re-added keys clear the exclusion.
     */
    fun applySmartMemberDiff(previousKeys: Set<String>, newKeys: Set<String>) {
        val removed = previousKeys - newKeys
        val added = newKeys - previousKeys
        if (removed.isEmpty() && added.isEmpty()) return
        val keys = loadSmartExclusions()
        var changed = false
        for (k in removed) {
            if (keys.add(k)) changed = true
        }
        for (k in added) {
            if (keys.remove(k)) changed = true
        }
        if (changed) saveSmartExclusions(keys)
    }
}
