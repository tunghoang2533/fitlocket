package com.example.fitlocket.ui.utils

import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder

/**
 * Singleton ImageLoader hỗ trợ animated GIF / WebP bằng Coil 2.x.
 * GifDecoder hoạt động trên mọi API level, phù hợp cho GIF từ CDN.
 */
object GifImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }

    private fun buildLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context.applicationContext)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                }
                add(GifDecoder.Factory())
            }
            .crossfade(true)
            .build()
}
