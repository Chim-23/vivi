package com.vivi.browser.download

object DownloadStorageLocation {
    /** 公共 `Download/vivi`（可被系统相册等扫描） */
    const val PUBLIC_DOWNLOAD = "public_download"

    /** `Android/data/<包名>/files/vivi` */
    const val APP_EXTERNAL = "app_external"

    /** `/data/data/<包名>/files/vivi` */
    const val APP_INTERNAL = "app_internal"

    fun normalize(raw: String?): String = when (raw) {
        APP_EXTERNAL, APP_INTERNAL -> raw
        else -> PUBLIC_DOWNLOAD
    }

    fun displayLabel(location: String): String = when (normalize(location)) {
        APP_INTERNAL -> "应用内部（最私密）"
        APP_EXTERNAL -> "应用专属外部"
        else -> "公共 Download/vivi"
    }

    fun subtitle(location: String): String = when (normalize(location)) {
        APP_INTERNAL -> "仅本应用可访问，卸载后通常删除，系统相册不会索引"
        APP_EXTERNAL -> "其他应用默认不可见，系统相册通常不会索引"
        else -> "文件管理器与系统相册可能扫描到"
    }

    val all: List<Pair<String, String>> = listOf(
        PUBLIC_DOWNLOAD to displayLabel(PUBLIC_DOWNLOAD),
        APP_EXTERNAL to displayLabel(APP_EXTERNAL),
        APP_INTERNAL to displayLabel(APP_INTERNAL),
    )
}

data class DownloadStorageMigrationResult(
    val filesMoved: Int,
    val filesFailed: Int,
    val recordsUpdated: Int,
)