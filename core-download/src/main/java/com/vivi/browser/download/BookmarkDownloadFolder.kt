package com.vivi.browser.download

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BookmarkDownloadFolder {

    const val FOLDER_NAME = "书签"
    const val AUTO_SYNC_FILE = "bookmarks.html"

    fun directory(): File = File(DownloadFileActions.viviDownloadDir(), FOLDER_NAME)

    fun ensureDir(): File = directory().also { it.mkdirs() }

    fun writeAutoSyncFile(html: String): File {
        val dir = ensureDir()
        val file = File(dir, AUTO_SYNC_FILE)
        file.writeText(html, Charsets.UTF_8)
        return file
    }

    fun writeManualExport(html: String): File {
        val dir = ensureDir()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "bookmarks-$stamp.html")
        file.writeText(html, Charsets.UTF_8)
        return file
    }

    fun listFiles(): List<File> =
        ensureDir()
            .listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    fun readText(fileName: String): String? {
        val file = File(ensureDir(), fileName)
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun deleteFile(fileName: String): Boolean {
        val file = File(ensureDir(), fileName)
        return file.isFile && file.delete()
    }
}