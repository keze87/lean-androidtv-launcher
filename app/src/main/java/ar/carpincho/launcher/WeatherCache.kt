package ar.carpincho.launcher

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Entrada cacheada del clima crudo de wttr.in para evitar spamear la API al volver a Home.
 */
data class CachedWeatherEntry(
    val cityKey: String,
    val rawJson: String,
    val fetchedAtMs: Long
)

/**
 * Caché liviano en disco (cacheDir) con TTL para el pronóstico de wttr.in.
 */
object WeatherCache {
    const val DEFAULT_TTL_MS = 30 * 60_000L       // 30 min
    const val MANUAL_COOLDOWN_MS = 60_000L        // 1 min mínimo entre refresh manuales

    private fun cacheFile(context: Context): File =
        File(context.applicationContext.cacheDir, "wttr_cache.json")

    suspend fun read(context: Context): CachedWeatherEntry? = withContext(Dispatchers.IO) {
        val file = cacheFile(context)
        if (!file.isFile) return@withContext null
        runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            CachedWeatherEntry(
                cityKey = obj.optString("cityKey", ""),
                rawJson = obj.optString("rawJson", ""),
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L)
            ).takeIf { it.rawJson.isNotBlank() && it.fetchedAtMs > 0L }
        }.getOrNull()
    }

    suspend fun write(
        context: Context,
        cityKey: String,
        rawJson: String,
        nowMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("cityKey", cityKey)
                put("rawJson", rawJson)
                put("fetchedAtMs", nowMs)
            }.toString()
            val tmp = File(context.applicationContext.cacheDir, "wttr_cache.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            tmp.renameTo(cacheFile(context))
        }
    }
}
