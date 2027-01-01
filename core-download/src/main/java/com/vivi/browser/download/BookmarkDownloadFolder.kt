package com.vivi.browser.download

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BookmarkDownloadFolder {

    const val FOLDER_NAME = "书签"
    const val AUTO_SYNC_FILE = "bookmarks.html"

    fun directory(context: Context, location: String): File =
        File(ViviDownloadStorage.ensureRoot(context, location), FOLDER_NAME)

    fun ensureDir(context: Context, location: String): File =
        directory(context, location).also { it.mkdirs() }

    fun writeAutoSyncFile(context: Context, location: String, html: String): File {
        val dir = ensureDir(context, location)
        val file = File(dir, AUTO_SYNC_FILE)
        file.writeText(html, Charsets.UTF_8)
        return file
    }

    fun writeManualExport(context: Context, location: String, html: String): File {
        val dir = ensureDir(context, location)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "bookmarks-$stamp.html")
        file.writeText(html, Charsets.UTF_8)
        return file
    }

    fun listFiles(context: Context, location: String): List<File> =
        ensureDir(context, location)
            .listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    fun readText(context: Context, location: String, fileName: String): String? {
        val file = File(ensureDir(context, location), fileName)
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun deleteFile(context: Context, location: String, fileName: String): Boolean {
        val file = File(ensureDir(context, location), fileName)
        return file.isFile && file.delete()
    }
}