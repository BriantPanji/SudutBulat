package com.sudutcorp.sudutbulat

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.sudutcorp.sudutbulat.core.notification.CriticalPushNotifier
import com.sudutcorp.sudutbulat.data.AppContainer
import com.sudutcorp.sudutbulat.data.DefaultAppContainer
import org.maplibre.android.MapLibre

/**
 * Custom application class hosting [AppContainer] and shared Coil [ImageLoader] with memory + disk cache.
 */
class SudutBulatApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        CriticalPushNotifier.ensureChannel(this)
        container = DefaultAppContainer(applicationContext)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
