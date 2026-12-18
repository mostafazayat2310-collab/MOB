package com.procut.studio.engine

import android.content.Context
import com.procut.studio.model.ProCutCatalog
import java.io.File
import java.io.FileOutputStream

/**
 * Extracts bundled IR WAVs, SFX WAVs, and Sticker PNGs from APK assets
 * into app internal filesDir once so FFmpegKit can open real filesystem paths.
 */
object AssetManagerHelper {

    fun ensureAssetsExtracted(context: Context) {
        extractDir(context, "ir")
        extractDir(context, "sfx")
        extractDir(context, "stickers")
    }

    private fun extractDir(context: Context, folder: String) {
        val outDir = File(context.filesDir, folder)
        if (!outDir.exists()) outDir.mkdirs()
        val list = try {
            context.assets.list(folder) ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }
        for (name in list) {
            val outFile = File(outDir, name)
            if (outFile.exists() && outFile.length() > 0L) continue
            try {
                context.assets.open("$folder/$name").use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun resolveIrPath(context: Context, irId: String, customIrPath: String = ""): String? {
        if (customIrPath.isNotBlank() && File(customIrPath).exists()) return customIrPath
        val room = ProCutCatalog.IR_LIBRARY.firstOrNull { it.id == irId } ?: return null
        val file = File(context.filesDir, "ir/${room.file}")
        if (!file.exists()) ensureAssetsExtracted(context)
        return if (file.exists() && file.length() > 0L) file.absolutePath else null
    }

    fun resolveSfxPath(context: Context, fileName: String): String? {
        val file = File(context.filesDir, "sfx/$fileName")
        if (!file.exists()) ensureAssetsExtracted(context)
        return if (file.exists()) file.absolutePath else null
    }

    fun resolveStickerPath(context: Context, fileName: String): String? {
        val file = File(context.filesDir, "stickers/$fileName")
        if (!file.exists()) ensureAssetsExtracted(context)
        return if (file.exists()) file.absolutePath else null
    }
}
