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
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Saved assemblies of modular + IMG/GIF widgets.
 *
 * Primary storage (survives launcher reinstall if the user keeps the folder):
 *   /storage/emulated/0/Documents/Romaster Launcher/RWidgets/
 *     index.json
 *     <Widget Name>/
 *       config.json
 *       preview.png
 *       media/
 *       fonts/
 *
 * Falls back to app-private filesDir/assembled_modules for migration.
 */
object AssembledModuleStore {

    data class Member(
        val kind: String, // "modular" | "gif"
        val relX: Float,
        val relY: Float,
        val width: Int,
        val height: Int,
        val zOrder: Int = 0,
        // Modular fields
        val modularFormula: String = "\$df(hh:mm)\$",
        val modularFontPath: String = "",
        val modularColor1: Int = 0xFFFFFFFF.toInt(),
        val modularColor2: Int = 0xFF00E5FF.toInt(),
        val modularGradient: Boolean = false,
        val modularTextSizeSp: Float = 28f,
        val modularBlendStrength: Float = 1f,
        val modularBlendCenter: Float = 0.5f,
        val modularGradientVertical: Boolean = true,
        val modularAlign: Int = android.view.Gravity.CENTER,
        // GIF fields
        val gifPath: String = "",
        val gifAspectMode: String = "fit",
        /** Live cover / URI formula e.g. $mi(cover)$ — refreshed while assembled. */
        val gifFormula: String = ""
    )

    data class Assembly(
        val id: String,
        val name: String,
        val previewPath: String,
        val totalW: Int,
        val totalH: Int,
        val members: List<Member>
    )

    private const val ROOT_FOLDER = "Romaster Launcher"
    private const val WIDGETS_FOLDER = "RWidgets"

    /**
     * Preferred: /storage/emulated/0/Documents/Romaster Launcher/RWidgets/
     * Fallback: app external files dir (still off private filesDir cache).
     */
    fun publicRoot(ctx: Context? = null): File {
        val preferred = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "$ROOT_FOLDER/$WIDGETS_FOLDER"
        )
        try {
            if ((preferred.exists() || preferred.mkdirs()) && preferred.canWrite()) {
                val probe = File(preferred, ".rw")
                probe.writeText("1")
                probe.delete()
                return preferred
            }
        } catch (_: Exception) {}
        // Fallback so saves still work without all-files access
        val base = ctx?.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: return preferred.apply { mkdirs() }
        return File(base, WIDGETS_FOLDER).apply { mkdirs() }
    }

    private fun legacyDir(ctx: Context): File =
        File(ctx.filesDir, "assembled_modules").apply { mkdirs() }

    private fun indexFile(ctx: Context): File = File(publicRoot(ctx), "index.json")

    private fun legacyIndex(ctx: Context): File = File(legacyDir(ctx), "assemblies.json")

    private fun safeFolderName(name: String, id: String): String {
        val base = name.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .take(48)
            .ifBlank { id }
        return base
    }

    fun list(ctx: Context): List<Assembly> {
        migrateLegacyIfNeeded(ctx)
        val f = indexFile(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i -> parseAssembly(arr.getJSONObject(i)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun get(ctx: Context, id: String): Assembly? = list(ctx).find { it.id == id }

    fun save(
        ctx: Context,
        name: String,
        totalW: Int,
        totalH: Int,
        members: List<Member>,
        preview: Bitmap
    ): Assembly {
        val id = "asm_" + UUID.randomUUID().toString().take(8)
        val folderName = uniqueFolderName(ctx, safeFolderName(name, id), id)
        val folder = File(publicRoot(ctx), folderName).apply { mkdirs() }
        val mediaDir = File(folder, "media").apply { mkdirs() }
        val fontsDir = File(folder, "fonts").apply { mkdirs() }

        val previewFile = File(folder, "preview.png")
        FileOutputStream(previewFile).use { out ->
            preview.compress(Bitmap.CompressFormat.PNG, 95, out)
        }

        val copiedMembers = members.map { m ->
            var out = m
            if (m.kind == "gif" && m.gifPath.isNotBlank()) {
                val src = File(m.gifPath)
                if (src.isFile) {
                    val dest = File(mediaDir, src.name.ifBlank { "img_${UUID.randomUUID().toString().take(6)}" })
                    try {
                        src.copyTo(dest, overwrite = true)
                        out = out.copy(gifPath = dest.absolutePath)
                    } catch (_: Exception) {}
                }
            }
            if (m.kind == "modular" && m.modularFontPath.isNotBlank()) {
                val src = File(m.modularFontPath)
                if (src.isFile) {
                    val dest = File(fontsDir, src.name.ifBlank { "font.ttf" })
                    try {
                        src.copyTo(dest, overwrite = true)
                        out = out.copy(modularFontPath = dest.absolutePath)
                    } catch (_: Exception) {}
                }
            }
            out
        }

        val assembly = Assembly(
            id = id,
            name = name,
            previewPath = previewFile.absolutePath,
            totalW = totalW.coerceAtLeast(1),
            totalH = totalH.coerceAtLeast(1),
            members = copiedMembers
        )
        // Per-widget config.json (self-contained)
        try {
            File(folder, "config.json").writeText(toJsonObject(assembly).toString())
        } catch (_: Exception) {}

        val all = list(ctx).toMutableList()
        all.add(assembly)
        writeAll(ctx, all)
        return assembly
    }

    fun delete(ctx: Context, id: String) {
        val all = list(ctx).toMutableList()
        val removed = all.filter { it.id == id }
        all.removeAll { it.id == id }
        removed.forEach { a ->
            // Delete whole widget folder when under public RWidgets
            try {
                val preview = File(a.previewPath)
                val folder = preview.parentFile
                if (folder != null && folder.absolutePath.contains(WIDGETS_FOLDER)) {
                    folder.deleteRecursively()
                } else {
                    File(a.previewPath).delete()
                    a.members.forEach { m ->
                        if (m.kind == "gif" && m.gifPath.isNotBlank()) {
                            try { File(m.gifPath).delete() } catch (_: Exception) {}
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        writeAll(ctx, all)
    }

    fun mediaFiles(ctx: Context): List<File> {
        return backupEntries(ctx).map { it.second }
    }

    /**
     * Files to embed in a launcher backup ZIP.
     * Paths are unique per assembly folder so multiple widgets never collide on
     * the same entry name (old bug: every preview became assembled_modules/preview.png).
     *
     *   assembled_modules/<Widget Name>/preview.png
     *   assembled_modules/<Widget Name>/config.json
     *   assembled_modules/<Widget Name>/media/<file>
     *   assembled_modules/<Widget Name>/fonts/<file>
     */
    fun backupEntries(ctx: Context): List<Pair<String, File>> {
        val out = mutableListOf<Pair<String, File>>()
        val usedZip = mutableSetOf<String>()
        fun add(zipPath: String, f: File) {
            if (!f.isFile || f.length() <= 0L) return
            if (zipPath in usedZip) return
            usedZip.add(zipPath)
            out.add(zipPath to f)
        }
        for (a in list(ctx)) {
            val folderName = try {
                File(a.previewPath).parentFile?.name?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: safeFolderName(a.name, a.id)
            val base = "assembled_modules/$folderName"
            try {
                val preview = File(a.previewPath)
                if (preview.isFile) add("$base/preview.png", preview)
                val parent = preview.parentFile
                if (parent != null) {
                    val config = File(parent, "config.json")
                    if (config.isFile) add("$base/config.json", config)
                }
            } catch (_: Exception) {}
            a.members.forEach { m ->
                if (m.gifPath.isNotBlank()) {
                    val g = File(m.gifPath)
                    if (g.isFile) add("$base/media/${g.name.ifBlank { "img.bin" }}", g)
                }
                if (m.modularFontPath.isNotBlank()) {
                    val f = File(m.modularFontPath)
                    if (f.isFile) add("$base/fonts/${f.name.ifBlank { "font.ttf" }}", f)
                }
            }
        }
        return out
    }

    fun exportJson(ctx: Context): JSONArray {
        val arr = JSONArray()
        list(ctx).forEach { arr.put(toJsonObject(it)) }
        return arr
    }

    fun importJson(ctx: Context, arr: JSONArray, mediaMap: Map<String, File> = emptyMap()) {
        val existing = list(ctx).toMutableList()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val parsed = parseAssembly(obj) ?: continue
            if (existing.any { it.id == parsed.id }) continue
            // Remap media into public RWidgets folder
            val folderName = uniqueFolderName(ctx, safeFolderName(parsed.name, parsed.id), parsed.id)
            val folder = File(publicRoot(ctx), folderName).apply { mkdirs() }
            val mediaDir = File(folder, "media").apply { mkdirs() }
            val fontsDir = File(folder, "fonts").apply { mkdirs() }
            var previewPath = parsed.previewPath
            val pKey = parsed.previewPath.substringAfterLast('/')
            // Prefer folder-scoped zip path; keep legacy flat assembled_modules/preview.png
            val mappedPreview =
                mediaMap[parsed.previewPath]
                    ?: mediaMap["assembled_modules/$folderName/preview.png"]
                    ?: mediaMap["assembled_modules/$pKey"]
                    ?: mediaMap["assembled_modules/preview.png"]
                    ?: mediaMap[pKey]
            if (mappedPreview != null && mappedPreview.isFile) {
                val dest = File(folder, "preview.png")
                try {
                    mappedPreview.copyTo(dest, overwrite = true)
                    previewPath = dest.absolutePath
                } catch (_: Exception) {}
            } else if (File(previewPath).isFile) {
                val dest = File(folder, "preview.png")
                try {
                    File(previewPath).copyTo(dest, overwrite = true)
                    previewPath = dest.absolutePath
                } catch (_: Exception) {}
            }
            val members = parsed.members.map { m ->
                var out = m
                if (m.kind == "gif" && m.gifPath.isNotBlank()) {
                    val key = m.gifPath.substringAfterLast('/')
                    val mapped = mediaMap[m.gifPath]
                        ?: mediaMap["assembled_modules/$folderName/media/$key"]
                        ?: mediaMap["assembled_modules/$folderName/$key"]
                        ?: mediaMap["media/$key"]
                        ?: mediaMap["assembled_modules/$key"]
                        ?: mediaMap[key]
                    val src = mapped ?: File(m.gifPath).takeIf { it.isFile }
                    if (src != null && src.isFile) {
                        val dest = File(mediaDir, src.name)
                        try {
                            src.copyTo(dest, overwrite = true)
                            out = out.copy(gifPath = dest.absolutePath)
                        } catch (_: Exception) {}
                    }
                }
                if (m.kind == "modular" && m.modularFontPath.isNotBlank()) {
                    val key = m.modularFontPath.substringAfterLast('/')
                    val mapped = mediaMap[m.modularFontPath]
                        ?: mediaMap["assembled_modules/$folderName/fonts/$key"]
                        ?: mediaMap["assembled_modules/$folderName/$key"]
                        ?: mediaMap["modular_fonts/$key"]
                        ?: mediaMap["assembled_modules/$key"]
                        ?: mediaMap[key]
                    val src = mapped ?: File(m.modularFontPath).takeIf { it.isFile }
                    if (src != null && src.isFile) {
                        val dest = File(fontsDir, src.name)
                        try {
                            src.copyTo(dest, overwrite = true)
                            out = out.copy(modularFontPath = dest.absolutePath)
                        } catch (_: Exception) {}
                    }
                }
                out
            }
            val assembly = parsed.copy(previewPath = previewPath, members = members)
            try {
                File(folder, "config.json").writeText(toJsonObject(assembly).toString())
            } catch (_: Exception) {}
            existing.add(assembly)
        }
        writeAll(ctx, existing)
    }

    private fun uniqueFolderName(ctx: Context, base: String, id: String): String {
        var name = base
        var n = 1
        val root = publicRoot(ctx)
        while (File(root, name).exists()) {
            name = "$base ($n)"
            n++
            if (n > 50) {
                name = "${base}_$id"
                break
            }
        }
        return name
    }

    private fun migrateLegacyIfNeeded(ctx: Context) {
        val legacy = legacyIndex(ctx)
        if (!legacy.exists()) return
        if (indexFile(ctx).exists()) {
            // Already on public store; leave legacy in place as backup
            return
        }
        try {
            val arr = JSONArray(legacy.readText())
            val migrated = mutableListOf<Assembly>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseAssembly(obj) ?: continue
                val folderName = uniqueFolderName(ctx, safeFolderName(parsed.name, parsed.id), parsed.id)
                val folder = File(publicRoot(ctx), folderName).apply { mkdirs() }
                val mediaDir = File(folder, "media").apply { mkdirs() }
                val fontsDir = File(folder, "fonts").apply { mkdirs() }
                var previewPath = parsed.previewPath
                val srcPreview = File(parsed.previewPath)
                if (srcPreview.isFile) {
                    val dest = File(folder, "preview.png")
                    try {
                        srcPreview.copyTo(dest, overwrite = true)
                        previewPath = dest.absolutePath
                    } catch (_: Exception) {}
                }
                val members = parsed.members.map { m ->
                    var out = m
                    if (m.gifPath.isNotBlank()) {
                        val src = File(m.gifPath)
                        if (src.isFile) {
                            val dest = File(mediaDir, src.name)
                            try {
                                src.copyTo(dest, overwrite = true)
                                out = out.copy(gifPath = dest.absolutePath)
                            } catch (_: Exception) {}
                        }
                    }
                    if (m.modularFontPath.isNotBlank()) {
                        val src = File(m.modularFontPath)
                        if (src.isFile) {
                            val dest = File(fontsDir, src.name)
                            try {
                                src.copyTo(dest, overwrite = true)
                                out = out.copy(modularFontPath = dest.absolutePath)
                            } catch (_: Exception) {}
                        }
                    }
                    out
                }
                val a = parsed.copy(previewPath = previewPath, members = members)
                try {
                    File(folder, "config.json").writeText(toJsonObject(a).toString())
                } catch (_: Exception) {}
                migrated.add(a)
            }
            writeAll(ctx, migrated)
        } catch (_: Exception) {}
    }

    private fun writeAll(ctx: Context, list: List<Assembly>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJsonObject(it)) }
        try {
            indexFile(ctx).writeText(arr.toString())
        } catch (_: Exception) {}
    }

    private fun toJsonObject(a: Assembly): JSONObject = JSONObject().apply {
        put("id", a.id)
        put("name", a.name)
        put("previewPath", a.previewPath)
        put("totalW", a.totalW)
        put("totalH", a.totalH)
        val mem = JSONArray()
        a.members.forEach { m ->
            mem.put(JSONObject().apply {
                put("kind", m.kind)
                put("relX", m.relX.toDouble())
                put("relY", m.relY.toDouble())
                put("width", m.width)
                put("height", m.height)
                put("zOrder", m.zOrder)
                put("modularFormula", m.modularFormula)
                put("modularFontPath", m.modularFontPath)
                put("modularColor1", m.modularColor1)
                put("modularColor2", m.modularColor2)
                put("modularGradient", m.modularGradient)
                put("modularTextSizeSp", m.modularTextSizeSp.toDouble())
                put("modularBlendStrength", m.modularBlendStrength.toDouble())
                put("modularBlendCenter", m.modularBlendCenter.toDouble())
                put("modularGradientVertical", m.modularGradientVertical)
                put("modularAlign", m.modularAlign)
                put("gifPath", m.gifPath)
                put("gifAspectMode", m.gifAspectMode)
                put("gifFormula", m.gifFormula)
            })
        }
        put("members", mem)
    }

    private fun parseAssembly(obj: JSONObject): Assembly? {
        return try {
            val memArr = obj.optJSONArray("members") ?: JSONArray()
            val members = mutableListOf<Member>()
            for (i in 0 until memArr.length()) {
                val m = memArr.optJSONObject(i) ?: continue
                members.add(
                    Member(
                        kind = m.optString("kind", "modular"),
                        relX = m.optDouble("relX", 0.0).toFloat(),
                        relY = m.optDouble("relY", 0.0).toFloat(),
                        width = m.optInt("width", 100),
                        height = m.optInt("height", 100),
                        zOrder = m.optInt("zOrder", i),
                        modularFormula = m.optString("modularFormula", "\$df(hh:mm)\$"),
                        modularFontPath = m.optString("modularFontPath", ""),
                        modularColor1 = m.optInt("modularColor1", 0xFFFFFFFF.toInt()),
                        modularColor2 = m.optInt("modularColor2", 0xFF00E5FF.toInt()),
                        modularGradient = m.optBoolean("modularGradient", false),
                        modularTextSizeSp = m.optDouble("modularTextSizeSp", 28.0).toFloat(),
                        modularBlendStrength = m.optDouble("modularBlendStrength", 1.0).toFloat(),
                        modularBlendCenter = m.optDouble("modularBlendCenter", 0.5).toFloat(),
                        modularGradientVertical = m.optBoolean("modularGradientVertical", true),
                        modularAlign = m.optInt("modularAlign", android.view.Gravity.CENTER),
                        gifPath = m.optString("gifPath", ""),
                        gifAspectMode = m.optString("gifAspectMode", "fit"),
                        gifFormula = m.optString("gifFormula", "")
                    )
                )
            }
            Assembly(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "Ensamble"),
                previewPath = obj.optString("previewPath", ""),
                totalW = obj.optInt("totalW", 200),
                totalH = obj.optInt("totalH", 200),
                members = members
            )
        } catch (_: Exception) {
            null
        }
    }
}
