package ar.carpincho.launcher

import android.content.Context
import android.content.SharedPreferences

/**
 * Mantiene compatibilidad exacta con las claves existentes de SharedPreferences.
 */
class LauncherPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): LauncherConfig {
        val rawFavs = (0 until FAVORITE_SLOTS).map { idx ->
            safeGetString("fav_slot_$idx", "")
        }
        return LauncherConfig(
            favoritePackages = normalizeFavorites(rawFavs),
            wallhavenQuery = safeGetString("wh_query", "").trim(),
            wallhavenSorting = normalizeWallhavenSorting(safeGetString("wh_sorting", DEFAULT_WALLHAVEN_SORTING)),
            wallhavenMinResolution = normalizeWallhavenResolution(
                safeGetString("wh_min_res", DEFAULT_WALLHAVEN_MIN_RESOLUTION)
            ),
            wallhavenApiKey = safeGetString("wh_apikey", "").trim(),
            autoRotateMinutes = normalizeRotateMinutes(safeGetInt("wh_rotate_min", DEFAULT_AUTO_ROTATE_MINUTES)),
            weatherCity = safeGetString("weather_city", "").trim(),
            useFahrenheit = safeGetBoolean("weather_f", false),
            defaultWallpaperUri = safeGetString("default_wallpaper_uri", "").trim(),
            hiddenPackages = normalizeHiddenPackages(safeGetStringSet("hidden_packages"))
        )
    }

    fun save(config: LauncherConfig) {
        val normalizedFavs = normalizeFavorites(config.favoritePackages)
        val normalizedHidden = normalizeHiddenPackages(config.hiddenPackages)
        prefs.edit().apply {
            for (idx in 0 until FAVORITE_SLOTS) {
                putString("fav_slot_$idx", normalizedFavs[idx])
            }
            putString("wh_query", config.wallhavenQuery.trim())
            putString("wh_sorting", normalizeWallhavenSorting(config.wallhavenSorting))
            putString("wh_min_res", normalizeWallhavenResolution(config.wallhavenMinResolution))
            putString("wh_apikey", config.wallhavenApiKey.trim())
            putInt("wh_rotate_min", normalizeRotateMinutes(config.autoRotateMinutes))
            putString("weather_city", config.weatherCity.trim())
            putBoolean("weather_f", config.useFahrenheit)
            putString("default_wallpaper_uri", config.defaultWallpaperUri.trim())
            // Copia defensiva: SharedPreferences no debe recibir referencias mutables compartidas
            putStringSet("hidden_packages", LinkedHashSet(normalizedHidden))
            apply()
        }
    }

    private fun safeGetString(key: String, defaultValue: String): String =
        try {
            prefs.getString(key, defaultValue) ?: defaultValue
        } catch (_: ClassCastException) {
            defaultValue
        }

    private fun safeGetInt(key: String, defaultValue: Int): Int =
        try {
            prefs.getInt(key, defaultValue)
        } catch (_: ClassCastException) {
            defaultValue
        }

    private fun safeGetBoolean(key: String, defaultValue: Boolean): Boolean =
        try {
            prefs.getBoolean(key, defaultValue)
        } catch (_: ClassCastException) {
            defaultValue
        }

    private fun safeGetStringSet(key: String): Set<String> =
        try {
            prefs.getStringSet(key, emptySet())?.toSet().orEmpty()
        } catch (_: ClassCastException) {
            emptySet()
        }

    companion object {
        private const val PREFS_NAME = "gtv_apple_launcher_prefs"
    }
}
