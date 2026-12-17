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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache

/**
 * Bounded in-memory icon cache (Nova-style).
 * Stores original drawables and pre-scaled bitmaps at the exact grid size.
 *
 * Scaled entries include the source drawable identity so a new icon-pack drawable
 * never reuses a previously scaled *default* bitmap for the same package.
 */
class IconCache(private val appContext: Context) {

    private val maxEntries: Int = run {
        val mb = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
        when {
            mb >= 384L -> 520
            mb >= 256L -> 400
            mb >= 128L -> 280
            else -> 160
        }
    }

    private val cache = object : LruCache<String, Drawable>(maxEntries) {
        override fun sizeOf(key: String, value: Drawable): Int = 1
    }

    @Synchronized
    fun get(key: String): Drawable? = cache.get(key)

    @Synchronized
    fun put(key: String, drawable: Drawable) {
        if (key.isBlank()) return
        cache.put(key, drawable)
    }

    /**
     * Return a bitmap drawable exactly [sizePx]×[sizePx].
     * Key includes [System.identityHashCode] of [source] so pack swaps invalidate automatically.
     */
    @Synchronized
    fun getScaled(baseKey: String, source: Drawable?, sizePx: Int): Drawable? {
        if (source == null) return null
        if (sizePx <= 0) return source
        val srcId = System.identityHashCode(source)
        val key = "$baseKey@$sizePx#$srcId"
        cache.get(key)?.let { return it }
        val scaled = scaleToBitmapDrawable(source, sizePx) ?: return source
        cache.put(key, scaled)
        return scaled
    }

    private fun scaleToBitmapDrawable(src: Drawable, sizePx: Int): Drawable? {
        return try {
            if (src is BitmapDrawable) {
                val b = src.bitmap
                if (b != null && !b.isRecycled && b.width == sizePx && b.height == sizePx) {
                    return src
                }
            }
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val copy = try {
                src.constantState?.newDrawable()?.mutate() ?: src.mutate()
            } catch (_: Exception) {
                src
            }
            copy.setBounds(0, 0, sizePx, sizePx)
            copy.draw(canvas)
            BitmapDrawable(appContext.resources, bmp)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    @Synchronized
    fun remove(key: String) {
        cache.remove(key)
    }

    /**
     * Drop all cache entries that mention [packageName]
     * (default:/pack: keys and any @size scaled variants).
     */
    @Synchronized
    fun removePackage(packageName: String) {
        if (packageName.isBlank()) return
        val needle = packageName
        val keys = cache.snapshot().keys.filter { key ->
            key.contains(needle)
        }
        keys.forEach { cache.remove(it) }
    }

    /** Drop pack-specific entries (including @size variants). */
    @Synchronized
    fun clearPack(packPackage: String?) {
        val keys = if (packPackage.isNullOrBlank()) {
            cache.snapshot().keys.filter { it.startsWith("pack:") }
        } else {
            val prefix = "pack:$packPackage:"
            cache.snapshot().keys.filter { it.startsWith(prefix) }
        }
        keys.forEach { cache.remove(it) }
    }

    /** Full wipe — use when switching icon packs so no stale scaled defaults remain. */
    @Synchronized
    fun clear() {
        cache.evictAll()
    }

    @Synchronized
    fun trimLight() {
        cache.trimToSize((cache.size() * 2 / 3).coerceAtLeast(48))
    }

    @Synchronized
    fun trimHard() {
        cache.trimToSize((cache.size() / 3).coerceAtLeast(24))
    }

    fun stats(): String = "icons=${cache.size()}/$maxEntries"
}
