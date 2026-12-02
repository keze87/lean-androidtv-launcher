package ar.carpincho.launcher

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest

@Composable
internal fun FavoritePickerOverlay(
    apps: List<InstalledApp>,
    favoritePackages: List<String>,
    slotIndex: Int,
    onDismiss: () -> Unit,
    onClearSlot: () -> Unit,
    onSelectApp: (InstalledApp) -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val firstAppFocusRequester = remember { FocusRequester() }
    val closeFocusRequester = remember { FocusRequester() }
    var sawFreshSelectDown by remember { mutableStateOf(false) }

    val currentSlotPkg = favoritePackages.getOrNull(slotIndex).orEmpty()
    val tvApps = remember(apps, filter) {
        if (filter == "MOBILE") emptyList() else apps.filter { it.type == AppType.TV }
    }
    val mobileApps = remember(apps, filter) {
        if (filter == "TV") emptyList() else apps.filter { it.type == AppType.MOBILE }
    }
    val firstVisiblePkg = remember(tvApps, mobileApps) {
        tvApps.firstOrNull()?.packageName ?: mobileApps.firstOrNull()?.packageName
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        val focusedApp = if (firstVisiblePkg != null) {
            runCatching { firstAppFocusRequester.requestFocus() }.isSuccess
        } else false
        if (!focusedApp) {
            runCatching { closeFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.84f))
                .onPreviewKeyEvent { keyEvent ->
                    val isSelectKey = keyEvent.key == Key.DirectionCenter ||
                        keyEvent.key == Key.Enter ||
                        keyEvent.key == Key.NumPadEnter
                    if (!isSelectKey) return@onPreviewKeyEvent false

                    when (keyEvent.type) {
                        KeyEventType.KeyDown -> {
                            if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                sawFreshSelectDown = true
                                false
                            } else true
                        }
                        KeyEventType.KeyUp -> {
                            if (!sawFreshSelectDown) true
                            else {
                                sawFreshSelectDown = false
                                false
                            }
                        }
                        else -> false
                    }
                }
                .padding(horizontal = 44.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color(0xFF101218).copy(alpha = 0.96f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Elegí la app para el Favorito #${slotIndex + 1}",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${apps.count { it.type == AppType.TV }} de Android TV • ${apps.count { it.type == AppType.MOBILE }} Móvil",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 12.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipTv("Todas", filter == "ALL") { filter = "ALL" }
                            FilterChipTv("Android TV", filter == "TV") { filter = "TV" }
                            FilterChipTv("Móvil", filter == "MOBILE") { filter = "MOBILE" }
                            if (currentSlotPkg.isNotBlank()) {
                                FilterChipTv("Vaciar slot", false, onClick = onClearSlot)
                            }
                            FilterChipTv(
                                label = "Cerrar",
                                selected = false,
                                modifier = Modifier.focusRequester(closeFocusRequester),
                                onClick = onDismiss
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (tvApps.isEmpty() && mobileApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No hay aplicaciones instaladas en esta categoría.",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(DrawerColumns),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 20.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (tvApps.isNotEmpty()) {
                                item(span = { GridItemSpan(DrawerColumns) }) {
                                    Text(
                                        text = "ANDROID TV",
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.5.sp
                                    )
                                }
                                items(tvApps, key = { "tv_${it.packageName}" }) { app ->
                                    PickerAppCard(
                                        app = app,
                                        isFavorite = favoritePackages.contains(app.packageName),
                                        focusRequester = if (app.packageName == firstVisiblePkg) firstAppFocusRequester else null,
                                        onClick = { onSelectApp(app) }
                                    )
                                }
                            }

                            if (mobileApps.isNotEmpty()) {
                                item(span = { GridItemSpan(DrawerColumns) }) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "APLICACIONES MÓVIL (SIDELOADED)",
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.5.sp
                                    )
                                }
                                items(mobileApps, key = { "mob_${it.packageName}" }) { app ->
                                    PickerAppCard(
                                        app = app,
                                        isFavorite = favoritePackages.contains(app.packageName),
                                        focusRequester = if (app.packageName == firstVisiblePkg) firstAppFocusRequester else null,
                                        onClick = { onSelectApp(app) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PickerAppCard(
    app: InstalledApp,
    isFavorite: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "picker_card_scale"
    )
    val shape = RoundedCornerShape(12.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(Color(0xFF1B1E29))
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) Color.White else Color.White.copy(alpha = 0.12f),
                    shape = shape
                )
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .combinedClickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            val context = LocalContext.current
            if (app.banner != null) {
                val bannerRequest = remember(app.packageName) {
                    ImageRequest.Builder(context)
                        .data(app.banner)
                        .size(280, 158)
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
                Image(
                    painter = rememberAsyncImagePainter(model = iconRequest),
                    contentDescription = app.label,
                    modifier = Modifier.size(44.dp)
                )
            }

            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(text = "★", color = Color(0xFFFFD54F), fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = app.label,
            color = if (isFocused) Color.White else Color.White.copy(alpha = 0.75f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================================
// AJUSTES DEL LAUNCHER CON SUBMENÚS (DIALOG AISLADO, SIN TECLADO ACCIDENTAL)
// ============================================================================
