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

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single source of truth for shared global bools.
 * Hosted by the Launcher; LiveWall reads/writes via ContentResolver.
 */
class SharedGlobalsProvider : ContentProvider() {

    companion object {
        private const val PREFS = "romaster_shared_globals_provider"
        private const val KEY_JSON = "bools_json"

        private const val MATCH_DIR = 1
        private const val MATCH_ITEM = 2

        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(SharedGlobalsContract.AUTHORITY, SharedGlobalsContract.PATH_BOOLS, MATCH_DIR)
            addURI(SharedGlobalsContract.AUTHORITY, "${SharedGlobalsContract.PATH_BOOLS}/*", MATCH_ITEM)
        }

        data class Entry(
            val name: String,
            var value: Boolean,
            var owner: String,
            var updatedAt: Long,
        )
    }

    private fun prefs() =
        context!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun loadAll(): MutableMap<String, Entry> {
        val map = linkedMapOf<String, Entry>()
        val raw = prefs().getString(KEY_JSON, null) ?: return map
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name", "").trim()
                if (name.isEmpty()) continue
                map[name] = Entry(
                    name = name,
                    value = o.optBoolean("value", false),
                    owner = o.optString("owner", SharedGlobalsContract.OWNER_LAUNCHER),
                    updatedAt = o.optLong("updated_at", 0L),
                )
            }
        } catch (_: Exception) {}
        return map
    }

    private fun saveAll(map: Map<String, Entry>) {
        val arr = JSONArray()
        map.values.forEach { e ->
            arr.put(JSONObject().apply {
                put("name", e.name)
                put("value", e.value)
                put("owner", e.owner)
                put("updated_at", e.updatedAt)
            })
        }
        prefs().edit().putString(KEY_JSON, arr.toString()).commit()
    }

    private fun toCursor(entries: Collection<Entry>): MatrixCursor {
        val c = MatrixCursor(
            arrayOf(
                SharedGlobalsContract.Columns.NAME,
                SharedGlobalsContract.Columns.VALUE,
                SharedGlobalsContract.Columns.OWNER,
                SharedGlobalsContract.Columns.UPDATED_AT,
            )
        )
        entries.sortedBy { it.name.lowercase() }.forEach { e ->
            c.addRow(
                arrayOf(
                    e.name,
                    if (e.value) 1 else 0,
                    e.owner,
                    e.updatedAt,
                )
            )
        }
        return c
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        MATCH_DIR -> SharedGlobalsContract.TYPE_DIR
        MATCH_ITEM -> SharedGlobalsContract.TYPE_ITEM
        else -> null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val map = loadAll()
        return when (matcher.match(uri)) {
            MATCH_DIR -> {
                // selection can be a name filter
                val filter = selection?.trim().orEmpty()
                if (filter.isNotEmpty()) {
                    val e = map[filter]
                    toCursor(if (e != null) listOf(e) else emptyList())
                } else {
                    toCursor(map.values)
                }
            }
            MATCH_ITEM -> {
                val name = uri.lastPathSegment?.trim().orEmpty()
                val e = map[name]
                toCursor(if (e != null) listOf(e) else emptyList())
            }
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        if (matcher.match(uri) != MATCH_DIR || values == null) return null
        val name = values.getAsString(SharedGlobalsContract.Columns.NAME)?.trim().orEmpty()
        if (name.isEmpty()) return null
        val value = (values.getAsInteger(SharedGlobalsContract.Columns.VALUE) ?: 0) != 0
        val owner = values.getAsString(SharedGlobalsContract.Columns.OWNER)
            ?.trim()
            ?.ifEmpty { null }
            ?: SharedGlobalsContract.OWNER_LAUNCHER
        val now = System.currentTimeMillis()
        val map = loadAll()
        if (map.containsKey(name)) {
            // already exists — treat as update of value/owner
            val e = map[name]!!
            e.value = value
            e.owner = owner
            e.updatedAt = now
        } else {
            map[name] = Entry(name, value, owner, now)
        }
        saveAll(map)
        val item = SharedGlobalsContract.itemUri(name)
        context?.contentResolver?.notifyChange(SharedGlobalsContract.CONTENT_URI, null)
        context?.contentResolver?.notifyChange(item, null)
        return item
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        if (values == null) return 0
        val map = loadAll()
        val name = when (matcher.match(uri)) {
            MATCH_ITEM -> uri.lastPathSegment?.trim().orEmpty()
            MATCH_DIR -> selection?.trim().orEmpty()
                .ifEmpty { values.getAsString(SharedGlobalsContract.Columns.NAME)?.trim().orEmpty() }
            else -> return 0
        }
        if (name.isEmpty()) return 0
        val e = map[name] ?: return 0
        var changed = false
        if (values.containsKey(SharedGlobalsContract.Columns.VALUE)) {
            val v = (values.getAsInteger(SharedGlobalsContract.Columns.VALUE) ?: 0) != 0
            if (e.value != v) {
                e.value = v
                changed = true
            }
        }
        if (values.containsKey(SharedGlobalsContract.Columns.OWNER)) {
            val o = values.getAsString(SharedGlobalsContract.Columns.OWNER)?.trim().orEmpty()
            if (o.isNotEmpty() && e.owner != o) {
                e.owner = o
                changed = true
            }
        }
        if (!changed && !values.containsKey(SharedGlobalsContract.Columns.VALUE)) return 0
        e.updatedAt = System.currentTimeMillis()
        saveAll(map)
        context?.contentResolver?.notifyChange(SharedGlobalsContract.CONTENT_URI, null)
        context?.contentResolver?.notifyChange(SharedGlobalsContract.itemUri(name), null)
        return 1
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        val map = loadAll()
        val name = when (matcher.match(uri)) {
            MATCH_ITEM -> uri.lastPathSegment?.trim().orEmpty()
            MATCH_DIR -> selection?.trim().orEmpty()
            else -> return 0
        }
        if (name.isEmpty()) return 0
        if (map.remove(name) == null) return 0
        saveAll(map)
        context?.contentResolver?.notifyChange(SharedGlobalsContract.CONTENT_URI, null)
        context?.contentResolver?.notifyChange(SharedGlobalsContract.itemUri(name), null)
        return 1
    }
}
