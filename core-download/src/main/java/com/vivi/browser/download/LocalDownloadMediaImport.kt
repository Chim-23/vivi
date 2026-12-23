package com.vivi.browser.download

import com.vivi.browser.data.dao.DownloadDao
import com.vivi.browser.data.entity.DownloadEntity
import java.io.File

data class LocalDownloadMediaImportResult(
    val imported: Int,
    val skippedDuplicate: Int,
    val skippedOther: Int,
)

object LocalDownloadMediaImport {

    private fun isMediaFileName(name: String): Boolean =
        ImageUrls.isImageFileName(name) || VideoUrls.isVideoFileName(name)

    fun scanMediaFiles(viviRoot: File): List<File> {
        if (!viviRoot.isDirectory) return emptyList()
        val out = mutableListOf<File>()
        fun walk(dir: File) {
            dir.listFiles()?.forEach { entry ->
                when {
                    entry.isDirectory -> {
                        if (entry.name == BookmarkDownloadFolder.FOLDER_NAME) return@forEach
                        walk(entry)
                    }
                    entry.isFile && isMediaFileName(entry.name) -> out.add(entry)
                }
            }
        }
        walk(viviRoot)
        return out
    }

    suspend fun importFromDownloadDir(downloadDao: DownloadDao): LocalDownloadMediaImportResult {
        val root = DownloadFileActions.viviDownloadDir()
        val candidates = scanMediaFiles(root)
        if (candidates.isEmpty()) {
            return LocalDownloadMediaImportResult(0, 0, 0)
        }
        val knownPaths = downloadDao.listAll().mapNotNull { entity ->
            runCatching {
                DownloadFileActions.resolveFile(entity.filePath, entity.fileName).canonicalPath
            }.getOrNull()
        }.toMutableSet()

        var imported = 0
        var skippedDuplicate = 0
        var skippedOther = 0
        for (file in candidates) {
            val path = runCatching { file.canonicalPath }.getOrNull() ?: continue
            if (path in knownPaths) {
                skippedDuplicate++
                continue
            }
            if (!file.isFile || file.length() <= 0L) {
                skippedOther++
                continue
            }
            val size = file.length()
            val created = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
            downloadDao.insert(
                DownloadEntity(
                    url = "file://$path",
                    filePath = file.absolutePath,
                    fileName = file.name,
                    status = "completed",
                    totalBytes = size,
                    downloadedBytes = size,
                    systemDownloadId = 0L,
                    createdAt = created,
                ),
            )
            knownPaths.add(path)
            imported++
        }
        return LocalDownloadMediaImportResult(imported, skippedDuplicate, skippedOther)
    }
}