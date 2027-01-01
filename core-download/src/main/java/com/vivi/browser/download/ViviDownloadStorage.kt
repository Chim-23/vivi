package com.vivi.browser.download

import android.content.Context
import android.os.Environment
import java.io.File

object ViviDownloadStorage {

    fun root(context: Context, location: String): File = when (DownloadStorageLocation.normalize(location)) {
        DownloadStorageLocation.APP_INTERNAL ->
            File(context.filesDir, "vivi")
        DownloadStorageLocation.APP_EXTERNAL ->
            File(context.getExternalFilesDir(null) ?: context.filesDir, "vivi")
        else ->
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "vivi",
            )
    }

    fun ensureRoot(context: Context, location: String): File {
        val dir = root(context, location)
        dir.mkdirs()
        if (DownloadStorageLocation.normalize(location) != DownloadStorageLocation.PUBLIC_DOWNLOAD) {
            val nomedia = File(dir, ".nomedia")
            if (!nomedia.exists()) {
                runCatching { nomedia.createNewFile() }
            }
        }
        return dir
    }

    fun allRoots(context: Context): List<File> =
        DownloadStorageLocation.all
            .map { root(context, it.first) }
            .distinctBy { it.absolutePath.trimEnd('/') }

    fun relativeWithinAnyViviRoot(context: Context, absolutePath: String): String? {
        if (absolutePath.isBlank()) return null
        val normalized = if (absolutePath.startsWith("/")) absolutePath else return null
        for (root in allRoots(context)) {
            val base = root.absolutePath.trimEnd('/')
            if (normalized == base || normalized.startsWith("$base/")) {
                return normalized.removePrefix(base).trimStart('/')
            }
        }
        return null
    }
}