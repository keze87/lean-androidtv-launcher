package ar.carpincho.launcher

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val BaseBannerWidth = 150.dp

internal val BannerRadius = 13.dp

internal val BannerShape = RoundedCornerShape(BannerRadius)

internal val OverscanHorizontal = 48.dp

internal val OverscanVertical = 20.dp

internal const val DrawerColumns = 5

internal const val SETTINGS_BANNER_KEY = "launcher_settings_banner"

internal val SmokedGlassBg = Color(0xFF121218).copy(alpha = 0.78f)

internal val SmokedGlassBorder = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.16f),
        Color.White.copy(alpha = 0.04f)
    )
)

internal val FocusBorderColor = Color.White.copy(alpha = 0.90f)

internal fun computeHomeBannerWidth(availableHeight: Dp): Dp {
    // 5 slots (clima + 4 favoritos) + 4*8dp gaps + 8dp + 14dp chevron = 54dp extra
    val maxSlotHeight = ((availableHeight - 54.dp) / 5f).coerceAtLeast(60.dp)
    val maxWidthFromHeight = maxSlotHeight * (16f / 9f)
    return minOf(BaseBannerWidth, maxWidthFromHeight)
}

internal fun computeDrawerBannerWidth(availableWidth: Dp): Dp {
    // 5 columnas + 4*14dp gaps + 24dp contentPadding = 80dp extra
    val maxWidthPerColumn = ((availableWidth - 80.dp) / DrawerColumns.toFloat()).coerceAtLeast(110.dp)
    return minOf(BaseBannerWidth, maxWidthPerColumn)
}

// ============================================================================
// FONDO WALLHAVEN (CROSSFADE 700ms + ZOOM-OUT 1.04f -> 1.0f)
// ============================================================================
