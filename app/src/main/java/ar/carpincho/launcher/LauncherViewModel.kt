package ar.carpincho.launcher

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Dueño del estado de datos del launcher (config, apps, fondos y clima).
 *
 * Las tareas largas son funciones suspend que invoca la UI desde un LaunchedEffect con clave:
 * así se cancelan solas al cambiar la clave o al salir de composición, sin jobs manuales.
 * El estado sobrevive a recreaciones de la Activity.
 */
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Application = application
    private val prefs = LauncherPrefs(appContext)

    var config: LauncherConfig by mutableStateOf(prefs.load())
        private set
    var installedApps: List<InstalledApp> by mutableStateOf(emptyList())
        private set
    var wallpapers: List<WallpaperItem> by mutableStateOf(emptyList())
        private set
    var wallIndex: Int by mutableIntStateOf(0)
        private set
    var wallhavenStatusMessage: String? by mutableStateOf(null)
        private set
    var weather: WeatherState by mutableStateOf(WeatherState())
        private set

    /** Se incrementa en cada pedido manual de clima; la UI lo usa como clave del efecto. */
    var weatherRefreshTick: Int by mutableIntStateOf(0)
        private set
    private var lastHandledWeatherTick = 0

    /** Índice siempre válido aunque la lista de fondos cambie. */
    val safeWallIndex: Int
        get() = if (wallpapers.isEmpty()) 0 else wallIndex.coerceIn(0, wallpapers.lastIndex)

    val currentWallpaper: WallpaperItem?
        get() = wallpapers.getOrNull(safeWallIndex)

    fun updateConfig(newConfig: LauncherConfig) {
        config = newConfig
        prefs.save(newConfig)
    }

    fun nextWallpaper(): Boolean {
        if (wallpapers.isEmpty()) return false
        wallIndex = (safeWallIndex + 1) % wallpapers.size
        return true
    }

    fun previousWallpaper(): Boolean {
        if (wallpapers.isEmpty()) return false
        wallIndex = if (safeWallIndex == 0) wallpapers.lastIndex else safeWallIndex - 1
        return true
    }

    /** Rota solo si hay más de un fondo; lo usa el temporizador automático. */
    fun advanceWallpaperAutomatically() {
        if (wallpapers.size > 1) wallIndex = (safeWallIndex + 1) % wallpapers.size
    }

    fun requestWeatherRefresh() {
        weather = weather.copy(isLoading = true, errorMessage = null)
        weatherRefreshTick++
    }

    // ------------------------------------------------------------------ Apps

    /** Recarga apps instaladas, arma favoritos iniciales y limpia un fondo por defecto roto. */
    suspend fun refreshApps() {
        val loaded = AppRepository.loadInstalledApps(appContext)
        installedApps = loaded

        // Primera configuración automática solo cuando todos los slots están vacíos
        if (config.favoritePackages.all { it.isBlank() } && loaded.isNotEmpty()) {
            val ordered = loaded.filter { it.type == AppType.TV } + loaded.filter { it.type == AppType.MOBILE }
            val defaults = normalizeFavorites(
                (0 until FAVORITE_SLOTS).map { ordered.getOrNull(it)?.packageName.orEmpty() }
            )
            updateConfig(config.copy(favoritePackages = defaults))
        }

        val uri = config.defaultWallpaperUri
        if (uri.isNotBlank()) {
            val accessible = withContext(Dispatchers.IO) {
                WallpaperStorage.isWallpaperUriAccessible(appContext, uri)
            }
            // Releemos config: pudo cambiar mientras se verificaba el archivo
            if (!accessible && config.defaultWallpaperUri == uri) {
                updateConfig(config.copy(defaultWallpaperUri = ""))
            }
        }
    }

    // ------------------------------------------------------------- Wallhaven

    /** Sincroniza fondos remotos: caché con TTL y reintentos acotados con espera creciente. */
    suspend fun syncWallhaven() {
        val cfg = config
        val queryKey = listOf(
            cfg.wallhavenQuery.trim().lowercase(),
            cfg.wallhavenSorting.trim().lowercase(),
            cfg.wallhavenMinResolution.trim().lowercase(),
            cfg.wallhavenApiKey.trim()
        ).joinToString("|")

        val cached = WallhavenCache.read(appContext)
        val cacheMatches = cached != null && cached.queryKey == queryKey
        val cacheFresh = cacheMatches &&
            (System.currentTimeMillis() - cached.fetchedAtMs) in 0 until WallhavenCache.DEFAULT_TTL_MS

        if (cacheMatches) {
            val parsed = LauncherApi.parseWallhavenJson(cached.rawJson)
            if (parsed is WallhavenResult.Success) {
                wallpapers = parsed.items
                wallIndex = 0
                wallhavenStatusMessage = null
                if (cacheFresh) return
            }
        } else {
            wallhavenStatusMessage = null
        }

        val retryDelaysMs = listOf(4_000L, 10_000L, 25_000L)
        var pageToFetch = if (cacheMatches) cached.nextPage else 1

        for (attempt in 0..retryDelaysMs.size) {
            val raw = LauncherApi.fetchWallhavenRaw(
                query = cfg.wallhavenQuery,
                sorting = cfg.wallhavenSorting,
                minResolution = cfg.wallhavenMinResolution,
                apiKey = cfg.wallhavenApiKey,
                page = pageToFetch
            )
            val failure: Pair<String, Boolean> = when (raw) {
                is LauncherApi.WallhavenRawResult.Error -> raw.message to raw.retryable
                is LauncherApi.WallhavenRawResult.Ok -> when (val parsed = LauncherApi.parseWallhavenJson(raw.json)) {
                    is WallhavenResult.Success -> {
                        WallhavenCache.write(
                            context = appContext,
                            queryKey = queryKey,
                            rawJson = raw.json,
                            nextPage = WallhavenCache.nextRotatingPage(pageToFetch)
                        )
                        wallpapers = parsed.items
                        wallIndex = 0
                        wallhavenStatusMessage = null
                        return
                    }

                    WallhavenResult.Empty -> {
                        if (pageToFetch > 1) {
                            // La página rotada quedó vacía: volvemos a la primera sin gastar reintento
                            pageToFetch = 1
                            continue
                        }
                        wallpapers = emptyList()
                        wallIndex = 0
                        wallhavenStatusMessage = "Wallhaven no devolvió resultados para esta búsqueda"
                        return
                    }

                    is WallhavenResult.Error -> parsed.message to parsed.retryable
                }
            }
            wallhavenStatusMessage = failure.first
            if (!failure.second || attempt >= retryDelaysMs.size) return
            delay(retryDelaysMs[attempt])
        }
    }

    // ----------------------------------------------------------------- Clima

    /** Re-interpreta el caché al instante al cambiar °C/°F, sin tocar la red. */
    suspend fun reparseCachedWeather() {
        val cached = WeatherCache.read(appContext)
        if (cached != null && cached.cityKey == config.weatherCity.trim().lowercase()) {
            weather = LauncherApi.parseWeatherJson(cached.rawJson, config.weatherCity, config.useFahrenheit)
        }
    }

    /**
     * Bucle de actualización del clima: caché con TTL, cooldown para pedidos manuales y
     * stale-on-error con backoff. Corre mientras el llamador no cancele el efecto.
     */
    suspend fun runWeatherUpdates() {
        val cityKey = config.weatherCity.trim().lowercase()
        val backoffMs = longArrayOf(15_000L, 30_000L, 60_000L, 5 * 60_000L, 20 * 60_000L)
        var retryStep = 0
        var forceManual = weatherRefreshTick != lastHandledWeatherTick
        lastHandledWeatherTick = weatherRefreshTick

        while (true) {
            val city = config.weatherCity
            val cached = WeatherCache.read(appContext)
            val cacheMatches = cached != null && cached.cityKey == cityKey
            val ageMs = if (cacheMatches) {
                (System.currentTimeMillis() - cached.fetchedAtMs).coerceAtLeast(0L)
            } else {
                Long.MAX_VALUE
            }

            if (cacheMatches) {
                weather = LauncherApi.parseWeatherJson(cached.rawJson, city, config.useFahrenheit)
            }

            val needsFetch = when {
                !cacheMatches -> true
                forceManual -> ageMs >= WeatherCache.MANUAL_COOLDOWN_MS
                else -> ageMs >= WeatherCache.DEFAULT_TTL_MS
            }
            forceManual = false

            if (!needsFetch) {
                delay((WeatherCache.DEFAULT_TTL_MS - ageMs).coerceAtLeast(1_000L))
                continue
            }

            val errorMessage: String? = when (val raw = LauncherApi.fetchWeatherRaw(city)) {
                is LauncherApi.WeatherRawResult.Error -> {
                    if (!cacheMatches) weather = LauncherApi.weatherErrorState(city, raw.message)
                    raw.message
                }
                is LauncherApi.WeatherRawResult.Ok -> {
                    val parsed = LauncherApi.parseWeatherJson(raw.json, city, config.useFahrenheit)
                    if (parsed.errorMessage == null) {
                        WeatherCache.write(appContext, cityKey, raw.json)
                        weather = parsed
                        null
                    } else {
                        if (!cacheMatches) weather = parsed
                        parsed.errorMessage
                    }
                }
            }

            if (errorMessage == null) {
                retryStep = 0
                delay(WeatherCache.DEFAULT_TTL_MS)
            } else {
                // Con caché válido se conservan los datos viejos y solo se marca el error
                if (cacheMatches) weather = weather.copy(isLoading = false, errorMessage = errorMessage)
                delay(backoffMs[retryStep.coerceAtMost(backoffMs.lastIndex)])
                retryStep++
            }
        }
    }

    // ---------------------------------------------------------------- Fondos

    /** Guarda el fondo remoto actual y, si se pide, lo fija como predeterminado. */
    suspend fun saveCurrentWallpaper(setAsDefault: Boolean): String {
        val url = currentWallpaper?.url
        if (url.isNullOrBlank()) return "No hay fondo remoto disponible para guardar"
        return when (val saved = WallpaperStorage.saveFromUrl(appContext, url)) {
            is WallpaperSaveResult.Success -> {
                if (setAsDefault) {
                    updateConfig(config.copy(defaultWallpaperUri = Uri.fromFile(saved.file).toString()))
                }
                when {
                    setAsDefault -> "Fijado como fondo por defecto ✓"
                    saved.alreadyExisted -> "Este fondo ya estaba guardado ✓"
                    else -> "Fondo guardado ✓"
                }
            }

            is WallpaperSaveResult.Error -> saved.message
        }
    }
}
