package com.vivi.browser.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast

private const val WECHAT_PACKAGE = "com.tencent.mm"

fun shareVideoLinkToWeChat(context: Context, videoUrl: String) {
    val url = videoUrl.trim()
    if (url.isBlank()) {
        Toast.makeText(context, "无有效视频地址", Toast.LENGTH_SHORT).show()
        return
    }
    val wechatIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
        setPackage(WECHAT_PACKAGE)
    }
    try {
        context.startActivity(wechatIntent)
    } catch (_: ActivityNotFoundException) {
        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            },
            "分享视频链接",
        )
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "未找到可分享的应用", Toast.LENGTH_SHORT).show()
        }
    }
}