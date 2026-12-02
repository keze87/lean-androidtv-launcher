package ar.carpincho.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest

@Composable
internal fun AllAppsGridPage(
    otherApps: List<InstalledApp>,
    gridState: LazyGridState,
    settingsFocusRequester: FocusRequester,
    lastFocusedKey: String,
    onItemFocused: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onAppLongClick: (InstalledApp) -> Unit,
    onNavigateBackToHome: () -> Unit
) {
    val itemFocusRequesters = remember(otherApps) {
        otherApps.associate { it.packageName to FocusRequester() }
    }

    // Restaura el foco al último ítem recordado del cajón o al primer ítem visible si ya no existe
    LaunchedEffect(Unit) {
        withFrameNanos { }
        val firstAppRequester = otherApps.firstOrNull()?.let { itemFocusRequesters[it.packageName] }
        val fallbackRequester = firstAppRequester ?: settingsFocusRequester
        val targetRequester = when {
            lastFocusedKey.isBlank() -> fallbackRequester
            lastFocusedKey == SETTINGS_BANNER_KEY -> settingsFocusRequester
            else -> itemFocusRequesters[lastFocusedKey] ?: fallbackRequester
        }
        val restored = runCatching { targetRequester.requestFocus() }.isSuccess
        if (!restored) {
            runCatching { fallbackRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = OverscanHorizontal, vertical = OverscanVertical),
        contentAlignment = Alignment.TopCenter
    ) {
        val bannerWidth = computeDrawerBannerWidth(maxWidth)
        val bannerHeight = bannerWidth * (9f / 16f)
        val gridWidth = (bannerWidth * DrawerColumns) + (14.dp * (DrawerColumns - 1)) + 24.dp

        LazyVerticalGrid(
            columns = GridCells.Fixed(DrawerColumns),
            state = gridState,
            modifier = Modifier
                .width(gridWidth)
                .fillMaxHeight()
                .graphicsLayer { clip = false },
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = SETTINGS_BANNER_KEY) {
                val ctx = LocalContext.current
                                SettingsLauncherBanner(
                    width = bannerWidth,
                    height = bannerHeight,
                    modifier = Modifier
                        .focusRequester(settingsFocusRequester)
                        .onFocusChanged { if (it.isFocused) onItemFocused(SETTINGS_BANNER_KEY) }
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionUp) {
                                onNavigateBackToHome()
                                true
                            } else false
                        },
                    onClick = onSettingsClick,
                    onLongClick = {
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .apply {
                                        data = android.net.Uri.fromParts("package", ctx.packageName, null)
                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                            )
                        }
                    }
                )
            }

            itemsIndexed(otherApps, key = { _, app -> app.packageName }) { index, app ->
                // Ajustes ocupa la posición 0, así que las apps arrancan en el índice 1
                val isFirstRow = index + 1 < DrawerColumns
                val requester = itemFocusRequesters[app.packageName]

                MonolithAppBanner(
                    app = app,
                    emptySlotIndex = null,
                    width = bannerWidth,
                    height = bannerHeight,
                    modifier = Modifier
                        .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
                        .onFocusChanged { if (it.isFocused) onItemFocused(app.packageName) }
                        .onPreviewKeyEvent { keyEvent ->
                            if (isFirstRow && keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionUp) {
                                onNavigateBackToHome()
                                true
                            } else false
                        },
                    onClick = { onLaunchApp(app) },
                    onLongClick = { onAppLongClick(app) }
                )
            }

        }
    }
}

// ============================================================================
// SLOT BASE 16:9 CON LONG-PRESS D-PAD DETERMINISTA Y ANIMACIONES TVOS
// ============================================================================

@Composable
internal fun SettingsLauncherBanner(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    FocusableTvBannerSlot(
        width = width,
        height = height,
        contentDesc = "Ajustes del launcher",
        modifier = modifier,
        focusBorderColor = FocusBorderColor,
        defaultBorder = BorderStroke(1.dp, SmokedGlassBorder),
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(SmokedGlassBg)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Ajustes",
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun MonolithAppBanner(
    app: InstalledApp?,
    emptySlotIndex: Int?,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val labelDesc = app?.label ?: "Espacio favorito ${(emptySlotIndex ?: 0) + 1} sin asignar"

    FocusableTvBannerSlot(
        width = width,
        height = height,
        contentDesc = labelDesc,
        modifier = modifier,
        focusBorderColor = FocusBorderColor,
        defaultBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        if (app != null) {
            val context = LocalContext.current
            if (app.banner != null) {
                val bannerRequest = remember(app.packageName) {
                    ImageRequest.Builder(context)
                        .data(app.banner)
                        .size(320, 180)
                        .crossfade(false)
                        .build()
                }
                Image(
                    painter = rememberAsyncImagePainter(model = bannerRequest),
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val iconRequest = remember(app.packageName) {
                    ImageRequest.Builder(context)
                        .data(app.icon)
                        .size(96, 96)
                        .crossfade(false)
                        .build()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1F2330), Color(0xFF11131A))
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(model = iconRequest),
                        contentDescription = null,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = app.label,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SmokedGlassBg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Favorito #${(emptySlotIndex ?: 0) + 1}",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp
                )
            }
        }
    }
}
