package ar.carpincho.launcher

import android.view.ViewConfiguration
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FocusableTvBannerSlot(
    width: Dp,
    height: Dp,
    contentDesc: String,
    modifier: Modifier = Modifier,
    focusBorderColor: Color = FocusBorderColor,
    defaultBorder: BorderStroke? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()
    val longPressTimeoutMs = remember {
        ViewConfiguration.getLongPressTimeout().toLong().coerceIn(450L, 800L)
    }

    var selectPressed by remember { mutableStateOf(false) }
    var longPressTriggered by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }

    fun cancelSelectState() {
        longPressJob?.cancel()
        longPressJob = null
        selectPressed = false
        longPressTriggered = false
    }

    LaunchedEffect(isFocused) {
        if (!isFocused) cancelSelectState()
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1.0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "bannerFocusScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1.0f else 0.85f,
        animationSpec = tween(durationMillis = 180),
        label = "bannerFocusAlpha"
    )
    val elevation by animateDpAsState(
        targetValue = if (isFocused) 12.dp else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "bannerFocusElevation"
    )

    val dpadKeyModifier = Modifier.onPreviewKeyEvent { keyEvent ->
        val isSelectKey = keyEvent.key == Key.DirectionCenter ||
                keyEvent.key == Key.Enter ||
                keyEvent.key == Key.NumPadEnter

        when {
            onLongClick != null && keyEvent.key == Key.Menu -> {
                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.nativeKeyEvent.repeatCount == 0) {
                    cancelSelectState()
                    onLongClick()
                }
                true
            }

            isSelectKey && keyEvent.type == KeyEventType.KeyDown -> {
                if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                    cancelSelectState()
                    selectPressed = true
                    if (onLongClick != null) {
                        longPressJob = scope.launch {
                            delay(longPressTimeoutMs)
                            if (selectPressed) {
                                longPressTriggered = true
                                selectPressed = false
                                onLongClick()
                            }
                        }
                    }
                } else if (onLongClick != null && selectPressed && !longPressTriggered) {
                    // Los controles remotos reales y adb mandan KeyDown repetidos al mantener OK:
                    // esa repetición es la señal estándar de pulsación larga
                    longPressJob?.cancel()
                    longPressJob = null
                    longPressTriggered = true
                    selectPressed = false
                    onLongClick()
                }
                // Consume siempre KeyDown de OK/Enter para evitar doble disparo con combinedClickable
                true
            }

            isSelectKey && keyEvent.type == KeyEventType.KeyUp -> {
                val shouldClick = selectPressed && !longPressTriggered
                cancelSelectState()
                if (shouldClick) onClick()
                true
            }

            else -> false
        }
    }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .semantics { contentDescription = contentDesc }
            .zIndex(if (isFocused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
                shadowElevation = elevation.toPx()
                shape = BannerShape
                ambientShadowColor = Color.Black.copy(alpha = 0.65f)
                spotShadowColor = Color.Black.copy(alpha = 0.85f)
                clip = false
            }
            .clip(BannerShape)
            .then(
                when {
                    isFocused -> Modifier
                        .border(2.dp, focusBorderColor, BannerShape)
                        .padding(2.dp)
                        .border(1.5.dp, Color.Black.copy(alpha = 0.55f), BannerShape)

                    defaultBorder != null -> Modifier.border(defaultBorder, BannerShape)
                    else -> Modifier
                }
            )
            .then(dpadKeyModifier)
            .focusable(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content(isFocused)
    }
}

// ============================================================================
// BANNERS DEL MONOLITO (RELOJ/CLIMA, AJUSTES Y APLICACIONES)
// ============================================================================
