package ar.carpincho.launcher

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
internal fun WallhavenBackgroundLayer(
    wallpaperUrl: String?,
    fallbackUrl: String? = null
) {
    val context = LocalContext.current
    var loadFailed by remember(wallpaperUrl) { mutableStateOf(false) }
    val effectiveUrl = if (loadFailed) fallbackUrl else wallpaperUrl

    Crossfade(
        targetState = effectiveUrl,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "wallhavenCrossfade"
    ) { url ->
        val zoomScale = remember(url) { Animatable(1.04f) }

        LaunchedEffect(url) {
            if (!url.isNullOrBlank()) {
                zoomScale.snapTo(1.04f)
                zoomScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
                )
            }
        }

        if (!url.isNullOrBlank()) {
            val request = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(1920, 1080)
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "Fondo de pantalla",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale.value
                        scaleY = zoomScale.value
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1A2238), Color(0xFF090B10))
                        )
                    )
            )
        }
    }
}

// ============================================================================
// PÁGINA 1: MONOLITO VERTICAL A LA DERECHA (CLIMA + 4 FAVORITOS + CHEVRON)
// ============================================================================
