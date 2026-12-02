package ar.carpincho.launcher

import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.NightsStay

import android.graphics.drawable.Drawable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import java.io.File

const val FAVORITE_SLOTS = 4
const val DEFAULT_WALLHAVEN_SORTING = "toplist"
const val DEFAULT_WALLHAVEN_MIN_RESOLUTION = "1920x1080"
const val DEFAULT_AUTO_ROTATE_MINUTES = 10
const val MAX_HIDDEN_PACKAGES = 256

val VALID_WALLHAVEN_SORTINGS: List<Pair<String, String>> = listOf(
    "toplist" to "Top List",
    "random" to "Aleatorio",
    "views" to "Más vistos"
)

val VALID_WALLHAVEN_RESOLUTIONS: List<Pair<String, String>> = listOf(
    "1920x1080" to "1080p",
    "2560x1440" to "1440p",
    "3840x2160" to "4K"
)

// 0 significa rotación automática desactivada
val VALID_ROTATE_INTERVALS: List<Pair<Int, String>> = listOf(
    0 to "Desactivada",
    5 to "5 min",
    10 to "10 min",
    15 to "15 min",
    30 to "30 min",
    60 to "60 min"
)

enum class AppType { TV, MOBILE }

@Immutable
data class InstalledApp(
    val packageName: String,
    val label: String,
    val type: AppType,
    val banner: Drawable?,
    val icon: Drawable
)

@Immutable
data class WallpaperItem(
    val id: String,
    val url: String,
    val resolution: String
)

@Immutable
data class HourlyForecast(
    val hour: String,
    val temp: String,
    val chanceOfRain: String,
    val weatherCode: Int
)

@Immutable
data class DayForecast(
    val label: String,
    val date: String,
    val maxTemp: String,
    val minTemp: String,
    val sunrise: String,
    val sunset: String,
    val moonPhase: String,
    val hourly: List<HourlyForecast>
)

@Immutable
data class WeatherState(
    val temp: String = "--°",
    val city: String = "Cargando...",
    val description: String = "Consultando clima...",
    val weatherCode: Int = 113,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feelsLike: String = "--",
    val humidity: String = "--",
    val wind: String = "--",
    val pressure: String = "--",
    val visibility: String = "--",
    val uvIndex: String = "--",
    val cloudCover: String = "--",
    val precipMm: String = "--",
    val today: DayForecast? = null,
    val tomorrow: DayForecast? = null
)

@Immutable
data class LauncherConfig(
    val favoritePackages: List<String> = List(FAVORITE_SLOTS) { "" },
    val wallhavenQuery: String = "",
    val wallhavenSorting: String = DEFAULT_WALLHAVEN_SORTING,
    val wallhavenMinResolution: String = DEFAULT_WALLHAVEN_MIN_RESOLUTION,
    val wallhavenApiKey: String = "",
    val autoRotateMinutes: Int = DEFAULT_AUTO_ROTATE_MINUTES,
    val weatherCity: String = "",
    val useFahrenheit: Boolean = false,
    val defaultWallpaperUri: String = "",
    val hiddenPackages: Set<String> = emptySet()
)

sealed interface WallhavenResult {
    data class Success(val items: List<WallpaperItem>) : WallhavenResult
    data object Empty : WallhavenResult
    data class Error(val message: String, val retryable: Boolean) : WallhavenResult
}

sealed interface WallpaperSaveResult {
    data class Success(val file: File, val alreadyExisted: Boolean = false) : WallpaperSaveResult
    data class Error(val message: String) : WallpaperSaveResult
}

sealed interface AppLaunchResult {
    data object Launched : AppLaunchResult
    data class Failed(val message: String) : AppLaunchResult
}

enum class LauncherBackAction {
    NONE,
    CLOSE_WEATHER_DETAIL,
    CLOSE_APP_ACTIONS,
    CLOSE_SETTINGS,
    CLOSE_SLOT_PICKER,
    CLOSE_GALLERY,
    RETURN_HOME
}

/**
 * Define la prioridad de cierre del botón BACK desde el overlay más interno hacia Home.
 */
fun launcherBackAction(
    showSettings: Boolean,
    pickingForSlot: Boolean,
    isGalleryMode: Boolean,
    currentPage: Int,
    showWeatherDetail: Boolean = false,
    showAppActions: Boolean = false
): LauncherBackAction = when {
    showWeatherDetail -> LauncherBackAction.CLOSE_WEATHER_DETAIL
    showAppActions -> LauncherBackAction.CLOSE_APP_ACTIONS
    showSettings -> LauncherBackAction.CLOSE_SETTINGS
    pickingForSlot -> LauncherBackAction.CLOSE_SLOT_PICKER
    isGalleryMode -> LauncherBackAction.CLOSE_GALLERY
    currentPage == 1 -> LauncherBackAction.RETURN_HOME
    else -> LauncherBackAction.NONE
}

/**
 * Garantiza la invariante de exactamente 4 slots sin duplicados ni espacios residuales.
 */
fun normalizeFavorites(raw: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    return List(FAVORITE_SLOTS) { index ->
        val candidate = raw.getOrNull(index)?.trim().orEmpty()
        if (candidate.isNotEmpty() && seen.add(candidate)) candidate else ""
    }
}

/**
 * Asigna un paquete a un slot y libera cualquier posición anterior que ya lo contuviera.
 */
fun assignFavoriteSlot(
    current: List<String>,
    slotIndex: Int,
    packageName: String
): List<String> {
    val normalized = normalizeFavorites(current).toMutableList()
    if (slotIndex !in 0 until FAVORITE_SLOTS) return normalized
    val cleanPkg = packageName.trim()
    for (i in normalized.indices) {
        if (normalized[i] == cleanPkg) normalized[i] = ""
    }
    normalized[slotIndex] = cleanPkg
    return normalized.toList()
}

fun clearFavoriteSlot(current: List<String>, slotIndex: Int): List<String> {
    val normalized = normalizeFavorites(current).toMutableList()
    if (slotIndex in 0 until FAVORITE_SLOTS) {
        normalized[slotIndex] = ""
    }
    return normalized.toList()
}

fun normalizeWallhavenSorting(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    return if (VALID_WALLHAVEN_SORTINGS.any { it.first == clean }) clean else DEFAULT_WALLHAVEN_SORTING
}

fun normalizeWallhavenResolution(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    return if (VALID_WALLHAVEN_RESOLUTIONS.any { it.first == clean }) clean else DEFAULT_WALLHAVEN_MIN_RESOLUTION
}

fun normalizeRotateMinutes(raw: Int): Int = when {
    raw < 0 -> DEFAULT_AUTO_ROTATE_MINUTES
    raw == 0 -> 0
    else -> raw.coerceIn(1, 1440)
}

fun normalizeHiddenPackages(raw: Set<String>?): Set<String> =
    raw.orEmpty()
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(MAX_HIDDEN_PACKAGES)
        .toSet()

fun formatRotateIntervalLabel(minutes: Int): String =
    VALID_ROTATE_INTERVALS.firstOrNull { it.first == minutes }?.second
        ?: if (minutes <= 0) "Desactivada" else "Cada $minutes min"

private val SUN_TIME_REGEX = Regex("""(\d{1,2}):(\d{2})\s*(AM|PM)?""", RegexOption.IGNORE_CASE)

fun isNightNow(sunrise: String, sunset: String): Boolean {
    fun parseMinutes(raw: String): Int? {
        val m = SUN_TIME_REGEX.find(raw.trim()) ?: return null
        var h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        val amPm = m.groupValues[3].uppercase()
        if (amPm == "PM" && h < 12) h += 12
        if (amPm == "AM" && h == 12) h = 0
        return h * 60 + min
    }
    val sr = parseMinutes(sunrise) ?: return false
    val ss = parseMinutes(sunset) ?: return false
    val cal = java.util.Calendar.getInstance()
    val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    return nowMin < sr || nowMin >= ss
}

fun weatherIconForCode(code: Int, isNight: Boolean = false): ImageVector = when (code) {
    113 -> if (isNight) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny
    143, 248, 260 -> Icons.Rounded.Air
    179, 182, 185, 227, 230, 323, 326, 329, 332, 335, 338, 368, 371, 374, 377 -> Icons.Rounded.AcUnit
    116, 119, 122 -> Icons.Rounded.Cloud
    200, 386, 389, 392, 395 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}
