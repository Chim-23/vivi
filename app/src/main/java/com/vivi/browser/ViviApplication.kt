package com.vivi.browser

import android.app.Application
import android.os.Build
import android.webkit.WebView
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ViviApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initWebViewProcess()
    }

    private fun initWebViewProcess() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val process = Application.getProcessName()
                if (packageName != process) {
                    WebView.setDataDirectorySuffix(process.replace(":", "_"))
                }
            }
        } catch (_: Exception) {
            // WebView 包不可用；界面层会提示
        }
    }
}