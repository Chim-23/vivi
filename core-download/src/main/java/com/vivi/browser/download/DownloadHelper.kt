package com.vivi.browser.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.vivi.browser.data.dao.DownloadDao
import com.vivi.browser.data.entity.DownloadEntity
import com.vivi.browser.data.prefs.UserPreferences
import kotlinx.coroutines.flow.first
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
@UnstableApi
class DownloadHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val userPreferences: UserPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val userAgentDefault =
        "${android.webkit.WebSettings.getDefaultUserAgent(context)} ViviBrowser/1.0"

    init {
        scope.launch {
            while (isActive) {
                syncDownloadManagerProgress()
                delay(500)
            }
        }
    }

    fun observeDownloadItems(): Flow<List<DownloadListItem>> =
        combine(
            downloadDao.observeAll().onStart {
                downloadDao.deleteCorruptInlineUrls()
            },
            fileExistenceRefreshTick(),
        ) { list, _ ->
            list.map(::toListItem)
        }

    /** 本地文件可能被系统文件管理删除，需周期性复检才能更新「已删除」状态。 */
    private fun fileExistenceRefreshTick(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(2_000)
        }
    }

    fun openDownloadFile(context: Context, item: DownloadListItem): Boolean =
        DownloadFileActions.openCompletedFile(context, item.filePath, item.fileName)

    fun openDownloadFolder(item: DownloadListItem): Boolean =
        DownloadFileActions.openInFileManager(context, item.filePath, item.fileName)

    suspend fun openViviDownloadFolder(): Boolean {
        val location = userPreferences.downloadStorageLocation.first()
        return DownloadFileActions.openViviFolder(context, location)
    }

    suspend fun migrateAllToPreferredStorage(): DownloadStorageMigrationResult {
        val location = userPreferences.downloadStorageLocation.first()
        return DownloadStorageMigration.migrateAllTo(context, downloadDao, location)
    }

    private suspend fun currentDownloadDir(): File {
        val location = userPreferences.downloadStorageLocation.first()
        return ViviDownloadStorage.ensureRoot(context, location)
    }

    suspend fun deleteDownloads(ids: List<Long>, removeLocalFiles: Boolean = true): Int {
        if (ids.isEmpty()) return 0
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val entries = downloadDao.getByIds(ids)
        for (entry in entries) {
            if (removeLocalFiles) {
                if (entry.systemDownloadId > 0L) {
                    runCatching { dm.remove(entry.systemDownloadId) }
                }
                val file = DownloadFileActions.resolveFile(context, entry.filePath, entry.fileName)
                if (file.isFile) {
                    runCatching { file.delete() }
                }
            }
        }
        downloadDao.deleteByIds(entries.map { it.id })
        return entries.size
    }

    suspend fun importLocalMediaFromDownloadDir(): LocalDownloadMediaImportResult =
        LocalDownloadMediaImport.importFromDownloadDir(context, downloadDao)

    suspend fun importLocalMediaFromFolderTree(treeUri: Uri): LocalDownloadMediaImportResult =
        LocalDownloadMediaImport.importFromDocumentTree(context, treeUri, downloadDao)

    fun enqueue(url: String, userAgent: String?, fileName: String?, referer: String? = null) {
        val name = fileName ?: MediaDownloadNames.randomViviName("bin")
        val ua = userAgent ?: userAgentDefault
        scope.launch {
            val dir = currentDownloadDir()
            val output = File(dir, name)
            val rowId = downloadDao.insert(
                DownloadEntity(
                    url = url,
                    filePath = output.absolutePath,
                    fileName = name,
                    status = "queued",
                    systemDownloadId = 0L,
                ),
            )
            runAppManagedDownload(rowId, url, output, referer, ua)
        }
    }

    /** 不走系统 DownloadManager，避免通知栏可见性限制（部分 ROM 对 HIDDEN/值 2 报错）。 */
    private suspend fun runAppManagedDownload(
        rowId: Long,
        url: String,
        output: File,
        referer: String?,
        userAgent: String,
    ) = withContext(Dispatchers.IO) {
        downloadDao.updateProgress(rowId, "running", 0, 0)
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 30_000
                readTimeout = 120_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                referer?.let { setRequestProperty("Referer", it) }
            }
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299) {
                downloadDao.updateProgress(rowId, "failed", 0, 0)
                return@withContext
            }
            val total = conn.contentLengthLong.coerceAtLeast(0L)
            conn.inputStream.use { input ->
                output.outputStream().use { out ->
                    val buffer = ByteArray(128 * 1024)
                    var downloaded = 0L
                    var lastReportAt = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportAt >= 400) {
                            lastReportAt = now
                            val effectiveTotal = if (total > 0) total else downloaded
                            downloadDao.updateProgress(rowId, "running", effectiveTotal, downloaded)
                        }
                    }
                }
            }
            val size = output.length().coerceAtLeast(0L)
            downloadDao.updateProgress(rowId, "completed", size, size)
        } catch (_: Exception) {
            runCatching { output.delete() }
            downloadDao.updateProgress(rowId, "failed", 0, 0)
        }
    }

    fun downloadImage(
        url: String,
        referer: String?,
        userAgent: String?,
        convertToJpeg: Boolean,
        fileName: String,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        scope.launch {
            val result = runCatching {
                val name = ImageUrls.sanitizeFileName(
                    fileName,
                    fallback = ImageUrls.suggestFileName(url, convertToJpeg),
                )
                if (InlineImageSave.isInlineSource(url)) {
                    downloadInlineImage(url, name, convertToJpeg)
                } else if (convertToJpeg) {
                    downloadAsJpeg(url, referer, userAgent ?: userAgentDefault, name)
                } else {
                    enqueue(url, userAgent, name, referer)
                    "已加入下载队列：$name"
                }
            }
            result.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { e ->
                    onResult(false, e.message ?: "下载失败")
                },
            )
        }
    }

    fun downloadVideo(
        url: String,
        referer: String?,
        userAgent: String?,
        convertToMp4: Boolean,
        fileName: String,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        scope.launch {
            val result = runCatching {
                val name = VideoUrls.sanitizeFileName(
                    fileName,
                    fallback = VideoUrls.suggestFileName(url, convertToMp4),
                )
                if (convertToMp4) {
                    downloadAsMp4(url, referer, userAgent ?: userAgentDefault, name)
                } else {
                    if (VideoUrls.isStreamManifest(url)) {
                        error("STREAM_MANIFEST")
                    }
                    enqueue(url, userAgent, name, referer)
                    "已加入下载队列：$name"
                }
            }
            result.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { e ->
                    val message = when (e.message) {
                        "STREAM_MANIFEST" -> "该链接为流媒体清单，需转成 MP4 后下载"
                        else -> e.message ?: "下载失败"
                    }
                    onResult(false, message)
                },
            )
        }
    }

    suspend fun renameCompletedDownload(id: Long, newFileName: String): String? {
        val entity = downloadDao.getById(id) ?: return "记录不存在"
        if (entity.status != "completed") return "仅可重命名已完成的下载"
        val file = DownloadFileActions.resolveFile(context, entity.filePath, entity.fileName)
        if (!file.isFile) return "本地文件不存在"
        val sanitized = VideoUrls.sanitizeFileName(newFileName, fallback = entity.fileName)
        if (sanitized == entity.fileName) return null
        val target = File(file.parentFile ?: currentDownloadDir(), sanitized)
        if (target.exists() && target.absolutePath != file.absolutePath) {
            return "文件名已存在"
        }
        if (!file.renameTo(target)) return "重命名失败"
        downloadDao.updateFileLocation(id, sanitized, target.absolutePath)
        return null
    }

    private suspend fun downloadInlineImage(
        sourceUrl: String,
        name: String,
        convertToJpeg: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val saved = InlineImageSave.saveToDownloads(
            context,
            currentDownloadDir(),
            sourceUrl,
            name,
            convertToJpeg,
        ).getOrThrow()
        downloadDao.insert(
            DownloadEntity(
                url = InlineImageSave.STORED_URL_MARKER,
                filePath = saved.absolutePath,
                fileName = saved.name,
                status = "completed",
                totalBytes = saved.length(),
                downloadedBytes = saved.length(),
            ),
        )
        "图片已保存：${saved.absolutePath}"
    }

    private suspend fun downloadAsJpeg(
        url: String,
        referer: String?,
        userAgent: String,
        name: String,
    ): String = withContext(Dispatchers.IO) {
        val dir = currentDownloadDir()
        val output = File(dir, name)
        val rowId = downloadDao.insert(
            DownloadEntity(
                url = url,
                filePath = output.absolutePath,
                fileName = name,
                status = "transcoding",
            ),
        )
        val transcode = ImageJpegTranscoder.transcodeUrlToJpeg(
            url = url,
            referer = referer,
            userAgent = userAgent,
            outputPath = output.absolutePath,
        )
        if (transcode.isSuccess) {
            val size = output.length().coerceAtLeast(0L)
            downloadDao.updateProgress(rowId, "completed", size, size)
            "图片已保存：${output.absolutePath}"
        } else {
            downloadDao.updateProgress(rowId, "failed", 0, 0)
            transcode.exceptionOrNull()?.let { throw it }
            error("转码失败")
        }
    }

    private suspend fun downloadAsMp4(
        url: String,
        referer: String?,
        userAgent: String?,
        name: String,
    ): String = withContext(Dispatchers.IO) {
        val dir = currentDownloadDir()
        val output = File(dir, name)
        val rowId = downloadDao.insert(
            DownloadEntity(
                url = url,
                filePath = output.absolutePath,
                fileName = name,
                status = "transcoding",
            ),
        )
        val transcode = VideoMp4Transcoder.transcodeToMp4(
            context = context,
            url = url,
            referer = referer,
            userAgent = userAgent,
            outputPath = output.absolutePath,
        )
        if (transcode.isSuccess) {
            val size = output.length().coerceAtLeast(0L)
            downloadDao.updateProgress(rowId, "completed", size, size)
            "MP4 已保存：${output.absolutePath}"
        } else {
            downloadDao.updateProgress(rowId, "failed", 0, 0)
            transcode.exceptionOrNull()?.let { throw it }
            error("转码失败")
        }
    }

    private suspend fun syncDownloadManagerProgress() {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val active = downloadDao.getActive()
        for (entry in active) {
            if (entry.systemDownloadId <= 0L) continue
            val query = DownloadManager.Query().setFilterById(entry.systemDownloadId)
            dm.query(query).use { cursor ->
                if (!cursor.moveToFirst()) {
                    if (entry.status != "failed") {
                        downloadDao.updateProgress(entry.id, "failed", 0, 0)
                    }
                    return@use
                }
                val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val soFarCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val dmStatus = cursor.getInt(statusCol)
                val soFar = cursor.getLong(soFarCol).coerceAtLeast(0L)
                val total = cursor.getLong(totalCol).coerceAtLeast(0L)
                val statusStr = when (dmStatus) {
                    DownloadManager.STATUS_SUCCESSFUL -> "completed"
                    DownloadManager.STATUS_FAILED -> "failed"
                    DownloadManager.STATUS_RUNNING -> "running"
                    DownloadManager.STATUS_PENDING -> "queued"
                    DownloadManager.STATUS_PAUSED -> "paused"
                    else -> entry.status
                }
                val effectiveTotal = if (total > 0) total else entry.totalBytes
                if (
                    statusStr != entry.status ||
                    soFar != entry.downloadedBytes ||
                    effectiveTotal != entry.totalBytes
                ) {
                    downloadDao.updateProgress(entry.id, statusStr, effectiveTotal, soFar)
                }
            }
        }
    }

    private fun toListItem(entity: DownloadEntity): DownloadListItem {
        val fileDeleted = entity.status == "completed" &&
            !DownloadFileActions.completedFileExists(context, entity.filePath, entity.fileName)
        val displayStatus = if (fileDeleted) "deleted" else entity.status

        val progress = when (displayStatus) {
            "completed" -> 1f
            "deleted", "failed" -> null
            "transcoding" -> null
            "running", "queued", "paused" -> {
                if (entity.totalBytes > 0) {
                    (entity.downloadedBytes.toFloat() / entity.totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                } else {
                    null
                }
            }
            else -> null
        }
        val statusLabel = when (displayStatus) {
            "queued" -> "等待中"
            "running" -> "下载中"
            "paused" -> "已暂停"
            "transcoding" -> "转码中"
            "completed" -> "已完成"
            "deleted" -> "已删除"
            "failed" -> "失败"
            else -> entity.status
        }
        val sizeLabel = if (fileDeleted) {
            "本地文件不存在"
        } else {
            formatSizeLabel(entity.downloadedBytes, entity.totalBytes, entity.status)
        }
        val done = entity.status == "completed" &&
            DownloadFileActions.completedFileExists(context, entity.filePath, entity.fileName)
        return DownloadListItem(
            id = entity.id,
            url = entity.url,
            fileName = entity.fileName,
            filePath = entity.filePath,
            createdAt = entity.createdAt,
            systemDownloadId = entity.systemDownloadId,
            status = displayStatus,
            progress = progress,
            statusLabel = statusLabel,
            sizeLabel = sizeLabel,
            canOpenFile = done,
            canOpenFolder = done || entity.status == "transcoding" || entity.status == "running",
        )
    }

    private fun formatSizeLabel(downloaded: Long, total: Long, status: String): String? {
        if (status == "transcoding") return "本机处理中…"
        if (downloaded <= 0 && total <= 0) return null
        return if (total > 0) {
            "${formatBytes(downloaded)} / ${formatBytes(total)}"
        } else {
            formatBytes(downloaded)
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "${kb.roundToInt()} KB"
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.getDefault(), "%.2f GB", gb)
    }
}