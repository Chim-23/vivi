package com.vivi.browser.download

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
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
                    entry.isDirectory -> walk(entry)
                    entry.isFile && isMediaFileName(entry.name) -> out.add(entry)
                }
            }
        }
        walk(viviRoot)
        return out
    }

    private fun scanMediaDocumentTree(context: Context, treeUri: Uri): List<ImportCandidate> {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val out = mutableListOf<ImportCandidate>()
        fun walk(doc: DocumentFile) {
            if (doc.isDirectory) {
                doc.listFiles().forEach { child -> walk(child) }
                return
            }
            if (!doc.isFile) return
            val name = doc.name?.trim().orEmpty()
            if (name.isEmpty() || !isMediaFileName(name)) return
            out.add(ImportCandidate(uri = doc.uri.toString(), fileName = name, localFile = null))
        }
        walk(root)
        return out
    }

    suspend fun importFromDownloadDir(
        context: Context,
        downloadDao: DownloadDao,
    ): LocalDownloadMediaImportResult {
        val files = ViviDownloadStorage.allRoots(context)
            .flatMap { dir -> scanMediaFiles(dir) }
            .distinctBy { it.canonicalPath }
        val candidates = files.map { file ->
            ImportCandidate(
                uri = "file://${file.absolutePath}",
                fileName = file.name,
                localFile = file,
            )
        }
        return importCandidates(context, downloadDao, candidates)
    }

    suspend fun importFromDocumentTree(
        context: Context,
        treeUri: Uri,
        downloadDao: DownloadDao,
    ): LocalDownloadMediaImportResult {
        val candidates = scanMediaDocumentTree(context, treeUri)
        return importCandidates(context, downloadDao, candidates)
    }

    private data class ImportCandidate(
        val uri: String,
        val fileName: String,
        val localFile: File?,
    )

    private suspend fun importCandidates(
        context: Context,
        downloadDao: DownloadDao,
        candidates: List<ImportCandidate>,
    ): LocalDownloadMediaImportResult {
        if (candidates.isEmpty()) {
            return LocalDownloadMediaImportResult(0, 0, 0)
        }
        val knownKeys = downloadDao.listAll().mapNotNull { entity -> dedupeKey(context, entity) }.toMutableSet()

        var imported = 0
        var skippedDuplicate = 0
        var skippedOther = 0
        for (candidate in candidates) {
            val key = dedupeKey(context, candidate) ?: continue
            if (key in knownKeys) {
                skippedDuplicate++
                continue
            }
            val file = candidate.localFile
            if (file != null) {
                if (!file.isFile || file.length() <= 0L) {
                    skippedOther++
                    continue
                }
                val size = file.length()
                val created = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                downloadDao.insert(
                    DownloadEntity(
                        url = candidate.uri,
                        filePath = file.absolutePath,
                        fileName = candidate.fileName,
                        status = "completed",
                        totalBytes = size,
                        downloadedBytes = size,
                        systemDownloadId = 0L,
                        createdAt = created,
                    ),
                )
            } else {
                val size = contentLength(context, candidate.uri)
                if (size <= 0L) {
                    skippedOther++
                    continue
                }
                downloadDao.insert(
                    DownloadEntity(
                        url = candidate.uri,
                        filePath = candidate.uri,
                        fileName = candidate.fileName,
                        status = "completed",
                        totalBytes = size,
                        downloadedBytes = size,
                        systemDownloadId = 0L,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            knownKeys.add(key)
            imported++
        }
        return LocalDownloadMediaImportResult(imported, skippedDuplicate, skippedOther)
    }

    private fun dedupeKey(@Suppress("UNUSED_PARAMETER") context: Context, entity: DownloadEntity): String? {
        if (DownloadFileActions.isContentPath(entity.filePath)) return entity.filePath
        return runCatching {
            DownloadFileActions.resolveFile(context, entity.filePath, entity.fileName).canonicalPath
        }.getOrNull()
    }

    private fun dedupeKey(@Suppress("UNUSED_PARAMETER") context: Context, candidate: ImportCandidate): String? {
        candidate.localFile?.let { file ->
            return runCatching { file.canonicalPath }.getOrNull()
        }
        if (DownloadFileActions.isContentPath(candidate.uri)) return candidate.uri
        return null
    }

    private fun contentLength(context: Context, uriString: String): Long =
        runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(uriString), "r")?.use { afd ->
                afd.length
            } ?: 0L
        }.getOrDefault(0L)
}