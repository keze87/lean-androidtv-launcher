package ar.carpincho.launcher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun HomeMonolithPage(
    weather: WeatherState,
    isForeground: Boolean,
    favoritePackages: List<String>,
    installedApps: List<InstalledApp>,
    weatherFocusRequester: FocusRequester,
    favFocusRequesters: List<FocusRequester>,
    pendingFocusSlot: Int?,
    onPendingFocusConsumed: () -> Unit,
    onWeatherClick: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onConfigureSlot: (Int) -> Unit,
    onNavigateToPage2: () -> Unit,
    onEnterGalleryMode: () -> Unit
) {
    val appByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var isLastFavoriteFocused by remember { mutableStateOf(false) }

    LaunchedEffect(pendingFocusSlot) {
        if (pendingFocusSlot != null) {
            val target = pendingFocusSlot.coerceIn(0, FAVORITE_SLOTS - 1)
            withFrameNanos { }
            runCatching { favFocusRequesters[target].requestFocus() }
            onPendingFocusConsumed()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = OverscanHorizontal, vertical = OverscanVertical)
            .graphicsLayer { clip = false },
        contentAlignment = Alignment.CenterEnd
    ) {
        val bannerWidth = computeHomeBannerWidth(maxHeight)
        val bannerHeight = bannerWidth * (9f / 16f)

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(bannerWidth)
                .graphicsLayer { clip = false },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Módulo reloj, fecha y clima (recompone de forma aislada al cambiar el minuto)
            WeatherClockBanner(
                isForeground = isForeground,
                weather = weather,
                width = bannerWidth,
                height = bannerHeight,
                modifier = Modifier
                    .focusRequester(weatherFocusRequester)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionLeft) {
                            onEnterGalleryMode()
                            true
                        } else false
                    },
                onClick = onWeatherClick
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Cuatro slots de apps favoritas
            for (slotIndex in 0 until FAVORITE_SLOTS) {
                val pkg = favoritePackages.getOrNull(slotIndex).orEmpty()
                val app = appByPkg[pkg]
                val isLast = slotIndex == FAVORITE_SLOTS - 1

                val slotModifier = Modifier
                    .focusRequester(favFocusRequesters[slotIndex])
                    .onFocusChanged { focusState ->
                        if (isLast) isLastFavoriteFocused = focusState.isFocused
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        when {
                            isLast && keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionDown -> {
                                onNavigateToPage2()
                                true
                            }

                            keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionLeft -> {
                                onEnterGalleryMode()
                                true
                            }

                            else -> false
                        }
                    }

                MonolithAppBanner(
                    app = app,
                    emptySlotIndex = slotIndex,
                    width = bannerWidth,
                    height = bannerHeight,
                    modifier = slotModifier,
                    onClick = {
                        if (app != null) onLaunchApp(app) else onConfigureSlot(slotIndex)
                    },
                    onLongClick = { onConfigureSlot(slotIndex) }
                )

                if (!isLast) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            PaginationDownIndicator(highlighted = isLastFavoriteFocused)
        }
    }
}

// ============================================================================
// PÁGINA 2: CAJÓN DE APLICACIONES EN GRILLA DE 5 COLUMNAS
// ============================================================================

@Composable
internal fun WeatherClockBanner(
    isForeground: Boolean,
    weather: WeatherState,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val appContext = LocalContext.current
    var currentTime by remember { mutableStateOf("--:--") }
    var currentDate by remember { mutableStateOf("") }

    // Sincronizado al cambio de minuto y pausado cuando el launcher no está en primer plano
    LaunchedEffect(isForeground) {
        if (!isForeground) return@LaunchedEffect
        val localeAr = Locale.forLanguageTag("es-AR")
        val is24h = android.text.format.DateFormat.is24HourFormat(appContext)
        val timeFmt = SimpleDateFormat(if (is24h) "HH:mm" else "h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE d MMM", localeAr)
        while (true) {
            val nowMs = System.currentTimeMillis()
            val now = Date(nowMs)
            currentTime = timeFmt.format(now)
            currentDate = dateFmt.format(now).replace(".", "").uppercase(localeAr)
            val delayToNextMinute = (60_000L - (nowMs % 60_000L)).coerceAtLeast(1_000L)
            delay(delayToNextMinute)
        }
    }

    val context = LocalContext.current
    var isOffline by remember { mutableStateOf(false) }

    // Observa conectividad de red y muestra un indicador sutil únicamente si no hay internet
    DisposableEffect(context) {
        val cm =
            context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager

        fun checkNow(): Boolean = runCatching {
            val active = cm?.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
        isOffline = !checkNow()
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                isOffline = !checkNow()
            }

            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: android.net.NetworkCapabilities
            ) {
                isOffline = !(
                        networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                                networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        )
            }

            override fun onLost(network: android.net.Network) {
                isOffline = !checkNow()
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    val compactTemp = weather.temp.replace("C", "").replace("F", "")

    FocusableTvBannerSlot(
        width = width,
        height = height,
        contentDesc = "Reloj $currentTime, $currentDate, clima ${weather.temp}, ${weather.description}",
        modifier = modifier,
        focusBorderColor = FocusBorderColor,
        defaultBorder = BorderStroke(1.dp, SmokedGlassBorder),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(SmokedGlassBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = currentTime,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentDate,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isOffline) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = "Sin conexión a internet",
                            tint = Color(0xFFEF9A9A),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Icon(
                        imageVector = weatherIconForCode(
                            weather.weatherCode,
                            isNightNow(weather.today?.sunrise.orEmpty(), weather.today?.sunset.orEmpty())
                        ),
                        contentDescription = weather.description,
                        tint = if (weather.errorMessage != null) Color.White.copy(alpha = 0.55f) else Color(0xFFFFD54F),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = compactTemp,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun PaginationDownIndicator(highlighted: Boolean) {
    val alpha by animateFloatAsState(
        targetValue = if (highlighted) 0.85f else 0.35f,
        animationSpec = tween(durationMillis = 200),
        label = "paginationChevronAlpha"
    )

    Canvas(modifier = Modifier.size(14.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.32f)
            lineTo(size.width * 0.50f, size.height * 0.68f)
            lineTo(size.width * 0.82f, size.height * 0.32f)
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = alpha),
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

// ============================================================================
// CHIP INTERACTIVO TV + MENÚ CONTEXTUAL DE APP EN CAJÓN
// ============================================================================
