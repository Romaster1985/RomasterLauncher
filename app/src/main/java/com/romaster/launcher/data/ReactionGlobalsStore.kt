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

import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Global bool variables for reaction recipes.
 *
 * Shared with LiveWall Engine via [SharedGlobalsProvider] (ContentResolver +
 * ContentObserver). Any app with the signature permission can read/write;
 * there are no listen/write lock modes — both sides edit true/false freely.
 */
object ReactionGlobalsStore {

    data class GlobalBool(
        val name: String,
        var value: Boolean,
        var updatedAt: Long = 0L,
    )

    /** Kept for binary/API compatibility with older call sites; always treated as shared. */
    enum class SyncMode {
        SHARED, WRITE, LISTEN;

        fun label(): String = when (this) {
            SHARED -> "Compartido"
            WRITE -> "Solo escribe"
            LISTEN -> "Solo escucha"
        }
    }

    fun interface OnBoolChanged {
        fun onChanged(name: String, value: Boolean)
    }

    private val listeners = mutableListOf<OnBoolChanged>()
    private val bridgeRegistered = AtomicBoolean(false)
    private var observer: ContentObserver? = null

    @Volatile private var cache: MutableMap<String, GlobalBool>? = null

    fun addListener(l: OnBoolChanged) {
        synchronized(listeners) {
            if (!listeners.contains(l)) listeners.add(l)
        }
    }

    fun removeListener(l: OnBoolChanged) {
        synchronized(listeners) { listeners.remove(l) }
    }

    private fun notifyChanged(name: String, value: Boolean) {
        val snap: List<OnBoolChanged>
        synchronized(listeners) { snap = listeners.toList() }
        snap.forEach {
            try { it.onChanged(name, value) } catch (_: Exception) {}
        }
    }

    private fun queryAll(context: Context): MutableMap<String, GlobalBool> {
        val out = linkedMapOf<String, GlobalBool>()
        try {
            context.contentResolver.query(
                SharedGlobalsContract.CONTENT_URI,
                null, null, null, null
            )?.use { c ->
                val iName = c.getColumnIndex(SharedGlobalsContract.Columns.NAME)
                val iVal = c.getColumnIndex(SharedGlobalsContract.Columns.VALUE)
                val iTs = c.getColumnIndex(SharedGlobalsContract.Columns.UPDATED_AT)
                while (c.moveToNext()) {
                    val name = c.getString(iName)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    val value = c.getInt(iVal) != 0
                    val ts = if (iTs >= 0) c.getLong(iTs) else 0L
                    out[name] = GlobalBool(name, value, ts)
                }
            }
        } catch (e: Exception) {
            try { FileLogger.log("SharedGlobals", "query: ${e.message}") } catch (_: Exception) {}
        }
        return out
    }

    private fun ensureCache(context: Context): MutableMap<String, GlobalBool> {
        cache?.let { return it }
        val map = queryAll(context)
        cache = map
        return map
    }

    private fun invalidateAndReload(context: Context) {
        val prev = cache?.mapValues { it.value.value } ?: emptyMap()
        val fresh = queryAll(context)
        cache = fresh
        for ((name, g) in fresh) {
            val old = prev[name]
            if (old != null && old != g.value) {
                notifyChanged(name, g.value)
            }
        }
        // New keys appearing from peer also matter for list UI; listeners only care about flips
    }

    fun listBools(context: Context): MutableList<GlobalBool> {
        return ensureCache(context).values
            .sortedBy { it.name.lowercase() }
            .map { it.copy() }
            .toMutableList()
    }

    fun getBool(context: Context, name: String, default: Boolean = false): Boolean {
        return ensureCache(context)[name]?.value ?: default
    }

    @Deprecated("Modes removed; always shared")
    fun getSyncMode(context: Context, name: String): SyncMode = SyncMode.SHARED

    @Deprecated("Modes removed; no-op")
    fun setSyncMode(context: Context, name: String, mode: SyncMode) {
        // no-op — both apps always share freely
    }

    fun setBool(
        context: Context,
        name: String,
        value: Boolean,
        fromRemote: Boolean = false,
    ): Boolean {
        val n = name.trim()
        if (n.isEmpty()) return false
        val map = ensureCache(context)
        val existing = map[n]
        if (existing != null && existing.value == value) return false
        if (existing == null) {
            return addBool(context, n, value)
        }
        val values = ContentValues().apply {
            put(SharedGlobalsContract.Columns.VALUE, if (value) 1 else 0)
        }
        return try {
            val rows = context.contentResolver.update(
                SharedGlobalsContract.itemUri(n), values, null, null
            )
            cache = null
            ensureCache(context)
            if (rows > 0) {
                notifyChanged(n, value)
                true
            } else false
        } catch (e: Exception) {
            try { FileLogger.log("SharedGlobals", "setBool: ${e.message}") } catch (_: Exception) {}
            false
        }
    }

    fun addBool(
        context: Context,
        name: String,
        initial: Boolean,
        mode: SyncMode = SyncMode.SHARED,
    ): Boolean {
        val n = name.trim()
        if (n.isEmpty()) return false
        val map = ensureCache(context)
        if (map.keys.any { it.equals(n, ignoreCase = true) }) return false
        val values = ContentValues().apply {
            put(SharedGlobalsContract.Columns.NAME, n)
            put(SharedGlobalsContract.Columns.VALUE, if (initial) 1 else 0)
            // Owner is informational only (who created); both apps can edit
            put(SharedGlobalsContract.Columns.OWNER, SharedGlobalsContract.OWNER_LAUNCHER)
        }
        return try {
            val uri = context.contentResolver.insert(SharedGlobalsContract.CONTENT_URI, values)
            cache = null
            ensureCache(context)
            uri != null
        } catch (e: Exception) {
            try { FileLogger.log("SharedGlobals", "addBool: ${e.message}") } catch (_: Exception) {}
            false
        }
    }

    fun deleteBool(context: Context, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        try {
            context.contentResolver.delete(SharedGlobalsContract.itemUri(n), null, null)
        } catch (_: Exception) {}
        cache = null
        ensureCache(context)
    }

    fun reloadFromDisk(context: Context) {
        cache = null
        ensureCache(context)
    }

    fun syncFromShared(context: Context, notify: Boolean = true): Int {
        val before = cache?.mapValues { it.value.value }
        cache = null
        ensureCache(context)
        if (notify && before != null) {
            val after = cache ?: return 0
            var n = 0
            for ((name, g) in after) {
                val old = before[name]
                if (old != null && old != g.value) {
                    notifyChanged(name, g.value)
                    n++
                }
            }
            return n
        }
        return 0
    }

    fun clearAll(context: Context) {
        try {
            val all = queryAll(context).keys.toList()
            for (name in all) {
                context.contentResolver.delete(SharedGlobalsContract.itemUri(name), null, null)
            }
        } catch (_: Exception) {}
        cache = null
    }

    fun ensureBridgeRegistered(context: Context) {
        if (!bridgeRegistered.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                onChange(selfChange, null)
            }
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                try {
                    invalidateAndReload(appCtx)
                } catch (_: Exception) {}
            }
        }
        observer = obs
        try {
            appCtx.contentResolver.registerContentObserver(
                SharedGlobalsContract.CONTENT_URI,
                true,
                obs
            )
        } catch (e: Exception) {
            bridgeRegistered.set(false)
            observer = null
            try { FileLogger.log("SharedGlobals", "observer: ${e.message}") } catch (_: Exception) {}
        }
        try {
            cache = null
            ensureCache(appCtx)
        } catch (_: Exception) {}
    }
}
