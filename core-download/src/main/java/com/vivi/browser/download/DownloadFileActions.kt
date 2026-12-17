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

    fun resolveFile(filePath: String, fileName: String): File {
        if (filePath.startsWith("/")) return File(filePath)
        return File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "vivi/$fileName",
        )
    }

    fun viviDownloadDir(): File =
        File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "vivi",
        )

    /** 内置播放器用的可读 URI（优先 content:// FileProvider，便于 ExoPlayer 读本地文件）。 */
    fun localPlaybackUri(context: Context, filePath: String, fileName: String): String? {
        val file = resolveFile(filePath, fileName)
        if (!file.isFile) return null
        return fileProviderUri(context, file)?.toString()
    }

    fun openVideoFile(context: Context, filePath: String, fileName: String): Boolean {
        val file = resolveFile(filePath, fileName)
        if (!file.isFile) return false
        val uri = fileProviderUri(context, file) ?: return false
        val mime = guessVideoMime(fileName)
        if (launchViewIntent(context, uri, mime)) return true
        return launchViewIntent(context, uri, "video/*")
    }

    private fun launchViewIntent(context: Context, uri: Uri, mime: String): Boolean {
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("video", uri)
        }
        val launch = Intent.createChooser(view, "播放视频").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("video", uri)
        }
        return startActivitySafe(context, launch)
    }

    fun openViviFolder(context: Context): Boolean {
        val dir = viviDownloadDir()
        dir.mkdirs()
        val docIntent = Intent(Intent.ACTION_VIEW).apply {
            data = documentsUriForViviFolder()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startActivitySafe(context, docIntent)) return true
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
        val file = resolveFile(filePath, fileName)
        val dir = file.parentFile ?: viviDownloadDir()
        if (dir.isDirectory) {
            val docUri = documentsUriForViviFolder()
            val docIntent = Intent(Intent.ACTION_VIEW).apply {
                data = docUri
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startActivitySafe(context, docIntent)) return true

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

    private fun documentsUriForViviFolder(): Uri =
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Download/vivi",
        )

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