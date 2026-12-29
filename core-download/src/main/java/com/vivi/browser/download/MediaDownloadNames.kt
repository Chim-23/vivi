package com.vivi.browser.download

import java.util.UUID

/** 下载默认短文件名：`vivi_` + 8 位随机片段 + 扩展名。 */
object MediaDownloadNames {

    fun randomViviName(ext: String): String {
        val safeExt = ext.trim().trimStart('.').ifBlank { "bin" }
        return "vivi_${UUID.randomUUID().toString().take(8)}.$safeExt"
    }
}