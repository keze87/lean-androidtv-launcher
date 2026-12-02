package ar.carpincho.launcher

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Entrada cacheada de Wallhaven para rotación inmediata al prender la tele y rotación de páginas.
 */
data class CachedWallhavenEntry(
    val queryKey: String,
    val rawJson: String,
    val nextPage: Int,
    val fetchedAtMs: Long
)

/**
 * Caché liviano en disco (cacheDir) con TTL de 4 horas para la lista de Wallhaven.
 */
object WallhavenCache {
    const val DEFAULT_TTL_MS = 4 * 60 * 60_000L // 4 horas
    private const val MAX_ROTATING_PAGES = 5

    private fun cacheFile(context: Context): File =
        File(context.applicationContext.cacheDir, "wallhaven_cache.json")

    fun nextRotatingPage(currentPage: Int): Int =
        if (currentPage >= MAX_ROTATING_PAGES) 1 else currentPage + 1

    suspend fun read(context: Context): CachedWallhavenEntry? = withContext(Dispatchers.IO) {
        val file = cacheFile(context)
        if (!file.isFile) return@withContext null
        runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            CachedWallhavenEntry(
                queryKey = obj.optString("queryKey", ""),
                rawJson = obj.optString("rawJson", ""),
                nextPage = obj.optInt("nextPage", 1).coerceIn(1, MAX_ROTATING_PAGES),
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L)
            ).takeIf { it.rawJson.isNotBlank() && it.fetchedAtMs > 0L }
        }.getOrNull()
    }

    suspend fun write(
        context: Context,
        queryKey: String,
        rawJson: String,
        nextPage: Int,
        nowMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("queryKey", queryKey)
                put("rawJson", rawJson)
                put("nextPage", nextPage.coerceIn(1, MAX_ROTATING_PAGES))
                put("fetchedAtMs", nowMs)
            }.toString()
            val tmp = File(context.applicationContext.cacheDir, "wallhaven_cache.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            tmp.renameTo(cacheFile(context))
        }
    }
}
