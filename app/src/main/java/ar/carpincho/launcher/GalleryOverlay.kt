package ar.carpincho.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun GalleryModeOverlay(
    focusRequester: FocusRequester,
    hasRemoteWallpapers: Boolean,
    statusNotice: String?,
    onNextWallpaper: () -> Unit,
    onPrevWallpaper: () -> Unit,
    onSaveWallpaper: ((String) -> Unit) -> Unit,
    onSetDefaultWallpaper: ((String) -> Unit) -> Unit,
    onExitGallery: () -> Unit
) {
    var showActions by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showHint by remember { mutableStateOf(true) }
    val saveActionFocus = remember { FocusRequester() }
    val closeActionFocus = remember { FocusRequester() }

    BackHandler(enabled = showActions) { showActions = false }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
        delay(2_800L)
        showHint = false
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2_800L)
            statusMessage = null
        }
    }

    LaunchedEffect(showActions) {
        withFrameNanos { }
        if (showActions) {
            val target = if (hasRemoteWallpapers) saveActionFocus else closeActionFocus
            runCatching { target.requestFocus() }
        } else {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (showActions) {
                    if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Back) {
                        showActions = false
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                when (keyEvent.type) {
                    KeyEventType.KeyDown -> when (keyEvent.key) {
                        Key.DirectionLeft, Key.DirectionDown -> {
                            if (hasRemoteWallpapers) onNextWallpaper()
                            else statusMessage = statusNotice ?: "No hay más fondos para mostrar"
                            true
                        }
                        Key.DirectionUp -> {
                            if (hasRemoteWallpapers) onPrevWallpaper()
                            else statusMessage = statusNotice ?: "No hay más fondos para mostrar"
                            true
                        }
                        Key.DirectionRight, Key.Back -> {
                            onExitGallery()
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Menu -> true
                        else -> false
                    }
                    KeyEventType.KeyUp -> when (keyEvent.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Menu -> {
                            showActions = true
                            true
                        }
                        else -> false
                    }
                    else -> false
                }
            }
            .padding(horizontal = OverscanHorizontal, vertical = OverscanVertical)
    ) {
        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val feedback = statusMessage ?: if (showActions && !hasRemoteWallpapers) statusNotice else null
            if (feedback != null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = feedback,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
            if (showActions) {
                Surface(
                    color = Color(0xE612141C),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.shadow(16.dp, RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasRemoteWallpapers) {
                            FilterChipTv(
                                label = if (isSaving) "Guardando..." else "Guardar fondo",
                                selected = false,
                                enabled = !isSaving,
                                modifier = Modifier.focusRequester(saveActionFocus)
                            ) {
                                isSaving = true
                                onSaveWallpaper { msg ->
                                    isSaving = false
                                    statusMessage = msg
                                }
                            }
                            FilterChipTv(
                                label = "Fijar por defecto",
                                selected = true,
                                enabled = !isSaving
                            ) {
                                isSaving = true
                                onSetDefaultWallpaper { msg ->
                                    isSaving = false
                                    statusMessage = msg
                                }
                            }
                        }
                        FilterChipTv(
                            label = "Cerrar",
                            selected = false,
                            modifier = Modifier.focusRequester(closeActionFocus)
                        ) { showActions = false }
                        FilterChipTv("Salir", false, onClick = onExitGallery)
                    }
                }
            } else if (showHint) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "→ Volver   •   ←/↓ Cambiar fondo   •   OK/Menu Opciones",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// SELECTOR DE FAVORITOS (DIALOG AISLADO + OPCIÓN VACIAR + ESTADO VACÍO)
// ============================================================================
