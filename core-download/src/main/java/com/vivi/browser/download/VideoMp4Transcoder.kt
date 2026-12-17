package com.vivi.browser.download

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

@UnstableApi
object VideoMp4Transcoder {
    suspend fun transcodeToMp4(
        context: Context,
        url: String,
        referer: String?,
        userAgent: String?,
        outputPath: String,
    ): Result<Unit> = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val headers = buildMap {
                referer?.let { put("Referer", it) }
                userAgent?.let { put("User-Agent", it) }
            }
            val httpFactory = DefaultHttpDataSource.Factory().apply {
                if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
            }
            val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
            val mediaSourceFactory = DefaultMediaSourceFactory(context)
                .setDataSourceFactory(dataSourceFactory)

            val transformerBuilder = Transformer.Builder(context)
            val factorySetter = runCatching {
                transformerBuilder.javaClass.getMethod(
                    "setMediaSourceFactory",
                    androidx.media3.exoplayer.source.MediaSource.Factory::class.java,
                )
            }.getOrNull()
                ?: runCatching {
                    transformerBuilder.javaClass.getMethod(
                        "experimentalSetMediaSourceFactory",
                        androidx.media3.exoplayer.source.MediaSource.Factory::class.java,
                    )
                }.getOrNull()

            if (factorySetter != null) {
                factorySetter.invoke(transformerBuilder, mediaSourceFactory)
            }
            val transformer = transformerBuilder.build()

            val listener = object : Transformer.Listener {
                override fun onCompleted(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                ) {
                    transformer.removeListener(this)
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    transformer.removeListener(this)
                    if (cont.isActive) cont.resume(Result.failure(exportException))
                }
            }
            transformer.addListener(listener)
            cont.invokeOnCancellation { transformer.removeListener(listener) }
            transformer.start(MediaItem.fromUri(url), outputPath)
        }
    }
}