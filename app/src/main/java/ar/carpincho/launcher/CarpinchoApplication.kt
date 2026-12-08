/**
 * Qué hace: Aplicación principal de Carpincho TV con límites de caché en Coil adaptados a dispositivos
 * de poca RAM y liberación en onTrimMemory.
 * Cómo se usa: Declarada en AndroidManifest.xml como android:name=".CarpinchoApplication".
 */
package ar.carpincho.launcher

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.imageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache

fun calcCoilMemoryPercent(isLowRam: Boolean): Double = if (isLowRam) 0.10 else 0.18

class CarpinchoApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(calcCoilMemoryPercent(isLowRam))
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(if (isLowRam) 25L * 1024L * 1024L else 50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            imageLoader.memoryCache?.clear()
        }
    }
}
