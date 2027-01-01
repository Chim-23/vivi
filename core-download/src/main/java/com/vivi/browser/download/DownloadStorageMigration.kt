package com.vivi.browser.download

import android.content.Context
import com.vivi.browser.data.dao.DownloadDao
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DownloadStorageMigration {

    /**
     * 将各存储根目录下已有文件合并到 [targetLocation] 对应目录，并更新下载库路径。
     */
    suspend fun migrateAllTo(
        context: Context,
        downloadDao: DownloadDao,
        targetLocation: String,
    ): DownloadStorageMigrationResult = withContext(Dispatchers.IO) {
        val target = ViviDownloadStorage.ensureRoot(context, targetLocation)
        val targetBase = target.absolutePath.trimEnd('/')
        var moved = 0
        var failed = 0

        for (source in ViviDownloadStorage.allRoots(context)) {
            val sourceBase = source.absolutePath.trimEnd('/')
            if (sourceBase == targetBase || !source.isDirectory) continue
            source.walkTopDown().forEach { file ->
                if (!file.isFile) return@forEach
                val rel = runCatching { file.relativeTo(source).path }.getOrNull() ?: return@forEach
                val dest = File(target, rel)
                if (dest.isFile && dest.absolutePath != file.absolutePath) return@forEach
                dest.parentFile?.mkdirs()
                if (dest.absolutePath == file.absolutePath) return@forEach
                val ok = file.renameTo(dest) ||
                    runCatching {
                        file.copyTo(dest, overwrite = false)
                        file.delete()
                        true
                    }.getOrDefault(false)
                if (ok) moved++ else failed++
            }
        }

        var recordsUpdated = 0
        for (entry in downloadDao.listAll()) {
            if (DownloadFileActions.isContentPath(entry.filePath)) continue
            val rel = ViviDownloadStorage.relativeWithinAnyViviRoot(context, entry.filePath)
                ?.takeIf { it.isNotBlank() }
                ?: entry.fileName
            val newFile = File(target, rel)
            val newPath = newFile.absolutePath
            val newName = newFile.name
            if (entry.filePath != newPath || entry.fileName != newName) {
                downloadDao.updateFileLocation(entry.id, newName, newPath)
                recordsUpdated++
            }
        }

        DownloadStorageMigrationResult(
            filesMoved = moved,
            filesFailed = failed,
            recordsUpdated = recordsUpdated,
        )
    }
}