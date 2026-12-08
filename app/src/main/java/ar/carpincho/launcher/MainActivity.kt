package ar.carpincho.launcher

import coil.imageLoader
import coil.request.ImageRequest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    // Solo se incrementa ante inicio inicial o pulsación explícita de HOME (onNewIntent)
    private val homeIntentTrigger = mutableIntStateOf(0)

    // Permite pausar tareas periódicas (clima, rotación, reloj) en background
    private val isForeground = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        val crashLog = CrashLogStore(java.io.File(filesDir, "logs"))
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            crashLog.record("uncaught:${thread.name}", error)
            previousHandler?.uncaughtException(thread, error)
        }
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            homeIntentTrigger.intValue = 1
        }
        setContent {
            MonolithTvLauncher(
                vm = viewModel,
                homeIntentTrigger = homeIntentTrigger.intValue,
                isForeground = isForeground.value
            )
        }
    }

    override fun onStart() {
        super.onStart()
        isForeground.value = true
    }

    override fun onStop() {
        super.onStop()
        isForeground.value = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Cualquier ACTION_MAIN (HOME o ícono del launcher) vuelve al inicio
        if (intent.action == Intent.ACTION_MAIN) {
            homeIntentTrigger.intValue++
        }
    }
}

@Composable
fun MonolithTvLauncher(
    vm: LauncherViewModel,
    homeIntentTrigger: Int,
    isForeground: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config = vm.config
    val installedApps = vm.installedApps
    val wallpapers = vm.wallpapers
    val weather = vm.weather
    val wallhavenStatusMessage = vm.wallhavenStatusMessage
    var manualWallpaperChangeTick by remember { mutableIntStateOf(0) }
    var packageBroadcastTick by remember { mutableIntStateOf(0) }

    // Navegación principal: 0 = Monolito 1x4 (Home), 1 = Cajón en grilla
    var currentPage by remember { mutableIntStateOf(0) }
    var isGalleryMode by remember { mutableStateOf(false) }
    var pendingHomeFocusSlot by remember { mutableStateOf<Int?>(null) }
    var lastDrawerFocusedKey by remember { mutableStateOf("") }
    val drawerGridState = rememberLazyGridState()

    // Overlays y feedback controlado
    var showSettings by remember { mutableStateOf(false) }
    var showWeatherDetail by remember { mutableStateOf(false) }
    var pickingForSlot by remember { mutableStateOf<Int?>(null) }
    var appActionsTarget by remember { mutableStateOf<InstalledApp?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    // FocusRequesters explícitos
    val weatherFocus = remember { FocusRequester() }
    val favFocusRequesters = remember { List(FAVORITE_SLOTS) { FocusRequester() } }
    val settingsBannerFocus = remember { FocusRequester() }
    val galleryFocus = remember { FocusRequester() }
    var hasAnyFocus by remember { mutableStateOf(false) }

    // Observa instalaciones/desinstalaciones de apps sin polling
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                packageBroadcastTick++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Limpia toast de feedback automáticamente
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3_000L)
            toastMessage = null
        }
    }

    // Apps visibles en el cajón: excluye las 4 favoritas y las ocultas por el usuario
    val otherApps = remember(installedApps, config.favoritePackages, config.hiddenPackages) {
        val favSet = config.favoritePackages.filter { it.isNotBlank() }.toSet()
        installedApps.filter { app ->
            app.packageName !in favSet && app.packageName !in config.hiddenPackages
        }
    }

    // Al iniciar o recibir pulsación real de HOME: vuelve a Home y enfoca el primer favorito
    LaunchedEffect(homeIntentTrigger) {
        if (homeIntentTrigger == 0) return@LaunchedEffect
        currentPage = 0
        isGalleryMode = false
        showSettings = false
        showWeatherDetail = false
        pickingForSlot = null
        appActionsTarget = null
        pendingHomeFocusSlot = 0
        withFrameNanos { }
        withFrameNanos { }
        runCatching { favFocusRequesters[0].requestFocus() }
        pendingHomeFocusSlot = null
    }

    // Carga inicial y ante cambios reales de paquetes (sin recargar PackageManager en cada onResume)
    LaunchedEffect(packageBroadcastTick) { vm.refreshApps() }

    // Fondos de Wallhaven: se re-sincroniza solo si cambia alguno de los parámetros de búsqueda
    LaunchedEffect(
        config.wallhavenQuery,
        config.wallhavenSorting,
        config.wallhavenMinResolution,
        config.wallhavenApiKey
    ) { vm.syncWallhaven() }

    // Rotación automática: se pausa en background, Ajustes o Galería y se reinicia tras cambio manual
    val rotationPaused = !isForeground || showSettings || isGalleryMode || showWeatherDetail || pickingForSlot != null
    LaunchedEffect(wallpapers, config.autoRotateMinutes, rotationPaused, manualWallpaperChangeTick) {
        if (rotationPaused || config.autoRotateMinutes <= 0 || wallpapers.size <= 1) return@LaunchedEffect
        val intervalMs = config.autoRotateMinutes * 60_000L
        while (true) {
            delay(intervalMs)
            vm.advanceWallpaperAutomatically()
        }
    }

    // Clima: solo en primer plano; se reinicia al cambiar ciudad o ante un pedido manual
    LaunchedEffect(config.weatherCity, isForeground, vm.weatherRefreshTick) {
        if (isForeground) vm.runWeatherUpdates()
    }

    // Cambiar °C/°F re-interpreta el caché sin tocar la red
    LaunchedEffect(config.useFahrenheit) { vm.reparseCachedWeather() }

    val safeWallIndex = vm.safeWallIndex
    val currentWallpaper = vm.currentWallpaper

    // Precarga el siguiente wallpaper en memoria/disco para que el crossfade sea instantáneo
    LaunchedEffect(safeWallIndex, wallpapers) {
        if (wallpapers.size > 1) {
            val nextWallpaper = wallpapers[(safeWallIndex + 1) % wallpapers.size]
            context.imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(nextWallpaper.url)
                    .size(1920, 1080)
                    .allowHardware(true)
                    .build()
            )
        }
    }

    fun restoreFocusOnHome(slotIndex: Int = 0) {
        val safeSlot = slotIndex.coerceIn(0, FAVORITE_SLOTS - 1)
        scope.launch {
            withFrameNanos { }
            runCatching { favFocusRequesters[safeSlot].requestFocus() }
        }
    }

    fun handleLaunchApp(app: InstalledApp) {
        when (val result = AppRepository.launchApp(context, app)) {
            AppLaunchResult.Launched -> Unit
            is AppLaunchResult.Failed -> toastMessage = result.message
        }
    }

    // Manejo de BACK de nivel principal (los Dialog manejan su propio BACK internamente)
    BackHandler(enabled = true) {
        when (
            launcherBackAction(
                showSettings = showSettings,
                pickingForSlot = pickingForSlot != null,
                isGalleryMode = isGalleryMode,
                currentPage = currentPage,
                showWeatherDetail = showWeatherDetail,
                showAppActions = appActionsTarget != null
            )
        ) {
            LauncherBackAction.CLOSE_WEATHER_DETAIL -> {
                showWeatherDetail = false
                scope.launch {
                    withFrameNanos { }
                    runCatching { weatherFocus.requestFocus() }
                }
            }

            LauncherBackAction.CLOSE_APP_ACTIONS -> appActionsTarget = null
            LauncherBackAction.CLOSE_SETTINGS -> showSettings = false
            LauncherBackAction.CLOSE_SLOT_PICKER -> {
                val slot = pickingForSlot ?: 0
                pickingForSlot = null
                restoreFocusOnHome(slot)
            }

            LauncherBackAction.CLOSE_GALLERY -> {
                isGalleryMode = false
                restoreFocusOnHome(0)
            }

            LauncherBackAction.RETURN_HOME -> {
                pendingHomeFocusSlot = FAVORITE_SLOTS - 1
                currentPage = 0
            }

            LauncherBackAction.NONE -> Unit
        }
    }

    val saveCurrentWallpaper: (Boolean, (String) -> Unit) -> Unit = { setAsDefault, onComplete ->
        scope.launch { onComplete(vm.saveCurrentWallpaper(setAsDefault)) }
    }

    val rightColumnScrimAlpha by animateFloatAsState(
        targetValue = if (currentPage == 0 && !isGalleryMode) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "rightScrimAlpha"
    )
    val page2ScrimAlpha by animateFloatAsState(
        targetValue = if (currentPage == 1) 0.78f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "page2ScrimAlpha"
    )
    val uiVisibilityAlpha by animateFloatAsState(
        targetValue = if (isGalleryMode) 0f else 1f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "galleryUiAlpha"
    )

    // Sin fondos remotos (offline o vacío) se usa el fondo por defecto guardado localmente
    val activeBackgroundSource = currentWallpaper?.url
        ?: config.defaultWallpaperUri.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080C))
            .onFocusChanged { hasAnyFocus = it.hasFocus }
            .onPreviewKeyEvent { keyEvent ->
                val noModalOpen = !showSettings && !showWeatherDetail &&
                        pickingForSlot == null && appActionsTarget == null
                if (!hasAnyFocus && !isGalleryMode && noModalOpen && keyEvent.type == KeyEventType.KeyDown) {
                    runCatching {
                        if (currentPage == 0) favFocusRequesters[0].requestFocus()
                        else settingsBannerFocus.requestFocus()
                    }
                    true
                } else {
                    false
                }
            }
    ) {
        // 1. Fondo Wallhaven / local con crossfade y zoom-out sutil
        WallhavenBackgroundLayer(
            wallpaperUrl = activeBackgroundSource,
            fallbackUrl = config.defaultWallpaperUri.takeIf { it.isNotBlank() }
        )

        // 2. Scrim lateral derecho en Página 1
        if (rightColumnScrimAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = rightColumnScrimAlpha }
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.66f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.68f)
                        )
                    )
            )
        }

        // 3. Scrim global oscuro para aislar la grilla en Página 2
        if (page2ScrimAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF08080C).copy(alpha = page2ScrimAlpha))
            )
        }

        // 4. Páginas verticales (Home Monolito <-> Cajón en Grilla)
        val slideOffsetPx = with(LocalDensity.current) { 32.dp.roundToPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = uiVisibilityAlpha
                    clip = false
                }
        ) {
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    val goingDown = targetState > initialState
                    val enter = fadeIn(
                        animationSpec = tween(320, easing = FastOutSlowInEasing)
                    ) + slideInVertically(
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        initialOffsetY = { if (goingDown) slideOffsetPx else -slideOffsetPx }
                    )
                    val exit = fadeOut(
                        animationSpec = tween(320, easing = FastOutSlowInEasing)
                    ) + slideOutVertically(
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        targetOffsetY = { if (goingDown) -slideOffsetPx else slideOffsetPx }
                    )
                    enter togetherWith exit
                },
                label = "launcherPageTransition"
            ) { page ->
                when (page) {
                    0 -> HomeMonolithPage(
                        weather = weather,
                        isForeground = isForeground,
                        favoritePackages = config.favoritePackages,
                        installedApps = installedApps,
                        weatherFocusRequester = weatherFocus,
                        favFocusRequesters = favFocusRequesters,
                        pendingFocusSlot = pendingHomeFocusSlot,
                        onPendingFocusConsumed = { pendingHomeFocusSlot = null },
                        onWeatherClick = { showWeatherDetail = true },
                        onLaunchApp = ::handleLaunchApp,
                        onConfigureSlot = { slotIdx -> pickingForSlot = slotIdx },
                        onNavigateToPage2 = { currentPage = 1 },
                        onEnterGalleryMode = { isGalleryMode = true }
                    )

                    else -> AllAppsGridPage(
                        otherApps = otherApps,
                        gridState = drawerGridState,
                        settingsFocusRequester = settingsBannerFocus,
                        lastFocusedKey = lastDrawerFocusedKey,
                        onItemFocused = { key -> lastDrawerFocusedKey = key },
                        onSettingsClick = { showSettings = true },
                        onLaunchApp = ::handleLaunchApp,
                        onAppLongClick = { app -> appActionsTarget = app },
                        onNavigateBackToHome = {
                            pendingHomeFocusSlot = FAVORITE_SLOTS - 1
                            currentPage = 0
                        }
                    )
                }
            }
        }

        // 5. Modo Galería (UI limpia a pantalla completa)
        if (isGalleryMode) {
            GalleryModeOverlay(
                focusRequester = galleryFocus,
                hasRemoteWallpapers = wallpapers.isNotEmpty(),
                statusNotice = wallhavenStatusMessage,
                onNextWallpaper = {
                    if (vm.nextWallpaper()) manualWallpaperChangeTick++
                },
                onPrevWallpaper = {
                    if (vm.previousWallpaper()) manualWallpaperChangeTick++
                },
                onSaveWallpaper = { onComplete -> saveCurrentWallpaper(false, onComplete) },
                onSetDefaultWallpaper = { onComplete -> saveCurrentWallpaper(true, onComplete) },
                onExitGallery = {
                    isGalleryMode = false
                    restoreFocusOnHome(0)
                }
            )
        }

        // 6. Selector de app para favorito (Dialog aislado)
        pickingForSlot?.let { targetSlot ->
            FavoritePickerOverlay(
                apps = installedApps,
                favoritePackages = config.favoritePackages,
                slotIndex = targetSlot,
                onDismiss = {
                    pickingForSlot = null
                    restoreFocusOnHome(targetSlot)
                },
                onClearSlot = {
                    vm.updateConfig(
                        config.copy(
                            favoritePackages = clearFavoriteSlot(config.favoritePackages, targetSlot)
                        )
                    )
                    pickingForSlot = null
                    restoreFocusOnHome(targetSlot)
                },
                onSelectApp = { app ->
                    vm.updateConfig(
                        config.copy(
                            favoritePackages = assignFavoriteSlot(config.favoritePackages, targetSlot, app.packageName),
                            hiddenPackages = config.hiddenPackages - app.packageName
                        )
                    )
                    pickingForSlot = null
                    restoreFocusOnHome(targetSlot)
                }
            )
        }

        // 7. Menú contextual de app en el cajón (Abrir / Info / Ocultar)
        appActionsTarget?.let { targetApp ->
            AppActionDialog(
                app = targetApp,
                onLaunch = {
                    appActionsTarget = null
                    handleLaunchApp(targetApp)
                },
                onOpenSystemInfo = {
                    appActionsTarget = null
                    if (!AppRepository.openAppSettings(context, targetApp)) {
                        toastMessage = "No se pudo abrir la información de ${targetApp.label}"
                    }
                },
                onHideApp = {
                    vm.updateConfig(
                        config.copy(
                            hiddenPackages = normalizeHiddenPackages(config.hiddenPackages + targetApp.packageName)
                        )
                    )
                    lastDrawerFocusedKey = ""
                    appActionsTarget = null
                    toastMessage = "${targetApp.label} ocultada del cajón"
                    scope.launch {
                        withFrameNanos { }
                        runCatching { settingsBannerFocus.requestFocus() }
                    }
                },
                onDismiss = { appActionsTarget = null }
            )
        }

        // 8. Ajustes del Launcher con submenús (Dialog aislado)
        if (showSettings) {
            SettingsOverlay(
                config = config,
                installedApps = installedApps,
                wallhavenStatusMessage = wallhavenStatusMessage,
                hasRemoteWallpapers = wallpapers.isNotEmpty(),
                onNextWallpaper = {
                    if (vm.nextWallpaper()) {
                        manualWallpaperChangeTick++
                    } else {
                        toastMessage = wallhavenStatusMessage ?: "No hay fondos disponibles para rotar"
                    }
                },
                onDismiss = {
                    showSettings = false
                    scope.launch {
                        withFrameNanos { }
                        runCatching { settingsBannerFocus.requestFocus() }
                    }
                },
                onSave = { newConfig ->
                    vm.updateConfig(newConfig)
                    showSettings = false
                    toastMessage = "Configuración guardada"
                    scope.launch {
                        withFrameNanos { }
                        runCatching { settingsBannerFocus.requestFocus() }
                    }
                }
            )
        }

        // 9. Pronóstico completo (Dialog aislado)
        if (showWeatherDetail) {
            WeatherDetailOverlay(
                weather = weather,
                onRefresh = {
                    vm.requestWeatherRefresh()
                },
                onDismiss = {
                    showWeatherDetail = false
                    scope.launch {
                        withFrameNanos { }
                        runCatching { weatherFocus.requestFocus() }
                    }
                }
            )
        }

        // 10. Toast minimalista de feedback / errores controlados
        toastMessage?.let { msg ->
            Surface(
                color = Color(0xE612141C),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = OverscanHorizontal, vertical = OverscanVertical)
            ) {
                Text(
                    text = msg,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
