package com.vivi.browser.download

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import java.io.File

object DownloadFileActions {
    private const val AUTHORITY_SUFFIX = ".fileprovider"

    fun isContentPath(filePath: String): Boolean = filePath.startsWith("content://")

    fun resolveFile(context: Context, filePath: String, fileName: String): File {
        if (isContentPath(filePath)) {
            error("content URI 请使用 localPlaybackUri / completedFileExists")
        }
        if (filePath.startsWith("/")) return File(filePath)
        val fallbackRoot = viviDownloadDir(context, DownloadStorageLocation.PUBLIC_DOWNLOAD)
        return File(fallbackRoot, fileName)
    }

    fun viviDownloadDir(context: Context, location: String): File =
        ViviDownloadStorage.root(context, location)

    /** 内置播放器用的可读 URI（优先 content:// FileProvider，便于 ExoPlayer 读本地文件）。 */
    fun localPlaybackUri(context: Context, filePath: String, fileName: String): String? {
        if (isContentPath(filePath)) {
            return filePath.takeIf { completedFileExists(context, filePath, fileName) }
        }
        val file = resolveFile(context, filePath, fileName)
        if (!file.isFile) return null
        return fileProviderUri(context, file)?.toString()
    }

    fun completedFileExists(context: Context, filePath: String, fileName: String): Boolean {
        if (isContentPath(filePath)) {
            return runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(filePath), "r")?.close()
                true
            }.getOrDefault(false)
        }
        return resolveFile(context, filePath, fileName).isFile
    }

    fun openCompletedFile(context: Context, filePath: String, fileName: String): Boolean {
        if (ImageUrls.isImageFileName(fileName)) {
            return openImageFile(context, filePath, fileName)
        }
        return openVideoFile(context, filePath, fileName)
    }

    fun openImageFile(context: Context, filePath: String, fileName: String): Boolean {
        if (isContentPath(filePath)) {
            val uri = Uri.parse(filePath)
            if (!completedFileExists(context, filePath, fileName)) return false
            val mime = guessImageMime(fileName)
            if (launchViewIntent(context, uri, mime, "查看图片")) return true
            return launchViewIntent(context, uri, "image/*", "查看图片")
        }
        val file = resolveFile(context, filePath, fileName)
        if (!file.isFile) return false
        val uri = fileProviderUri(context, file) ?: return false
        val mime = guessImageMime(fileName)
        if (launchViewIntent(context, uri, mime, "查看图片")) return true
        return launchViewIntent(context, uri, "image/*", "查看图片")
    }

    fun openVideoFile(context: Context, filePath: String, fileName: String): Boolean {
        if (isContentPath(filePath)) {
            val uri = Uri.parse(filePath)
            if (!completedFileExists(context, filePath, fileName)) return false
            val mime = guessVideoMime(fileName)
            if (launchViewIntent(context, uri, mime, "播放视频")) return true
            return launchViewIntent(context, uri, "video/*", "播放视频")
        }
        val file = resolveFile(context, filePath, fileName)
        if (!file.isFile) return false
        val uri = fileProviderUri(context, file) ?: return false
        val mime = guessVideoMime(fileName)
        if (launchViewIntent(context, uri, mime, "播放视频")) return true
        return launchViewIntent(context, uri, "video/*", "播放视频")
    }

    private fun guessImageMime(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".bmp") -> "image/bmp"
            else -> "image/jpeg"
        }
    }

    private fun launchViewIntent(context: Context, uri: Uri, mime: String, chooserTitle: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("file", uri)
        }
        val launch = Intent.createChooser(view, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("file", uri)
        }
        return startActivitySafe(context, launch)
    }

    fun openViviFolder(context: Context, location: String): Boolean {
        val dir = ViviDownloadStorage.ensureRoot(context, location)
        if (DownloadStorageLocation.normalize(location) == DownloadStorageLocation.PUBLIC_DOWNLOAD) {
            val docIntent = Intent(Intent.ACTION_VIEW).apply {
                data = documentsUriForPublicViviFolder()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafe(context, docIntent)) return true
        }
        val folderUri = fileProviderUri(context, dir)
        if (folderUri != null) {
            val folderIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafe(context, folderIntent)) return true
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null) {
            val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafe(context, downloadsIntent)) return true
        }
        return false
    }

    fun openInFileManager(context: Context, filePath: String, fileName: String): Boolean {
        val file = resolveFile(context, filePath, fileName)
        val dir = file.parentFile
        if (dir != null && dir.isDirectory) {
            val docUri = if (isUnderPublicVivi(context, dir)) documentsUriForPublicViviFolder() else null
            if (docUri != null) {
                val docIntent = Intent(Intent.ACTION_VIEW).apply {
                    data = docUri
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (startActivitySafe(context, docIntent)) return true
            }

            val folderUri = fileProviderUri(context, dir)
            if (folderUri != null) {
                val folderIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(folderUri, DocumentsContract.Document.MIME_TYPE_DIR)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (startActivitySafe(context, folderIntent)) return true
            }
        }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null) {
            val downloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafe(context, downloadsIntent)) return true
        }

        return if (file.isFile) openVideoFile(context, filePath, fileName) else false
    }

    private fun documentsUriForPublicViviFolder(): Uri =
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Download/vivi",
        )

    private fun isUnderPublicVivi(context: Context, dir: File): Boolean {
        val public = ViviDownloadStorage.root(context, DownloadStorageLocation.PUBLIC_DOWNLOAD)
        val base = public.absolutePath.trimEnd('/')
        val path = dir.absolutePath.trimEnd('/')
        return path == base || path.startsWith("$base/")
    }

    private fun fileProviderUri(context: Context, file: File): Uri? =
        runCatching {
            FileProvider.getUriForFile(
                context,
                context.packageName + AUTHORITY_SUFFIX,
                file,
            )
        }.getOrNull()

    private fun guessVideoMime(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".webm") -> "video/webm"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".m3u8") -> "application/vnd.apple.mpegurl"
            else -> "video/*"
        }
    }

    private fun startActivitySafe(context: Context, intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
}