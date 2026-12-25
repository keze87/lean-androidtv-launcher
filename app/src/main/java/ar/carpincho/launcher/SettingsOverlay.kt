package ar.carpincho.launcher

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsSection { MAIN, WALLHAVEN, WALLPAPERS, WEATHER, HIDDEN_APPS }

private enum class TextFieldPrompt { WALLHAVEN_QUERY, WALLHAVEN_API_KEY, WEATHER_CITY }

@Composable
internal fun SettingsOverlay(
    config: LauncherConfig,
    installedApps: List<InstalledApp>,
    wallhavenStatusMessage: String?,
    hasRemoteWallpapers: Boolean,
    onNextWallpaper: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (LauncherConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(config) }
    var activeSection by remember { mutableStateOf(SettingsSection.MAIN) }
    var lastMainSection by remember { mutableStateOf(SettingsSection.WALLHAVEN) }
    var activeTextPrompt by remember { mutableStateOf<TextFieldPrompt?>(null) }
    var savedWallpapers by remember { mutableStateOf<List<java.io.File>>(emptyList()) }
    LaunchedEffect(Unit) {
        savedWallpapers = withContext(Dispatchers.IO) { WallpaperStorage.listSaved(context) }
    }
    var localFeedback by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }

    val mainRowRequesters = remember {
        mapOf(
            SettingsSection.WALLHAVEN to FocusRequester(),
            SettingsSection.WALLPAPERS to FocusRequester(),
            SettingsSection.WEATHER to FocusRequester(),
            SettingsSection.HIDDEN_APPS to FocusRequester()
        )
    }
    val subSectionInitialFocus = remember { FocusRequester() }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        localFeedback = "Importando imagen..."
        scope.launch {
            when (val result = WallpaperStorage.importFromUri(context, uri)) {
                is WallpaperSaveResult.Success -> {
                    draft = draft.copy(defaultWallpaperUri = Uri.fromFile(result.file).toString())
                    savedWallpapers = withContext(Dispatchers.IO) { WallpaperStorage.listSaved(context) }
                    localFeedback = "Imagen importada y fijada como fondo por defecto ✓"
                }
                is WallpaperSaveResult.Error -> {
                    // Nunca asigna una URI fallida o inaccesible como fondo por defecto
                    localFeedback = result.message
                }
            }
            isImporting = false
        }
    }

    LaunchedEffect(activeSection) {
        withFrameNanos { }
        if (activeSection == SettingsSection.MAIN) {
            runCatching {
                (mainRowRequesters[lastMainSection] ?: mainRowRequesters.getValue(SettingsSection.WALLHAVEN))
                    .requestFocus()
            }
        } else {
            runCatching { subSectionInitialFocus.requestFocus() }
        }
    }

    LaunchedEffect(localFeedback) {
        if (localFeedback != null && !isImporting) {
            delay(3_200L)
            localFeedback = null
        }
    }

    val appLabelByPkg = remember(installedApps) { installedApps.associate { it.packageName to it.label } }

    Dialog(
        onDismissRequest = {
            if (activeSection != SettingsSection.MAIN) {
                activeSection = SettingsSection.MAIN
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color(0xFF12141C),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .width(650.dp)
                    .heightIn(max = 480.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeSection) {
                        SettingsSection.MAIN -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Configuración del Launcher",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FilterChipTv(
                                    label = "Siguiente fondo",
                                    selected = false,
                                    enabled = hasRemoteWallpapers,
                                    onClick = onNextWallpaper
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val sortLabel = VALID_WALLHAVEN_SORTINGS
                                    .firstOrNull { it.first == draft.wallhavenSorting }?.second ?: draft.wallhavenSorting
                                val resLabel = VALID_WALLHAVEN_RESOLUTIONS
                                    .firstOrNull { it.first == draft.wallhavenMinResolution }?.second
                                    ?: draft.wallhavenMinResolution

                                SettingsMenuRow(
                                    title = "Wallhaven y rotación",
                                    subtitle = buildString {
                                        append(draft.wallhavenQuery.ifBlank { "Todos los fondos" })
                                        append(" • $sortLabel • $resLabel • ")
                                        append(formatRotateIntervalLabel(draft.autoRotateMinutes))
                                    },
                                    modifier = Modifier.focusRequester(mainRowRequesters.getValue(SettingsSection.WALLHAVEN)),
                                    onClick = {
                                        lastMainSection = SettingsSection.WALLHAVEN
                                        activeSection = SettingsSection.WALLHAVEN
                                    }
                                )

                                SettingsMenuRow(
                                    title = "Fondos locales y por defecto",
                                    subtitle = buildString {
                                        append(if (draft.defaultWallpaperUri.isNotBlank()) "Fondo por defecto activo" else "Sin fondo por defecto")
                                        append(" • ${savedWallpapers.size} guardados")
                                    },
                                    modifier = Modifier.focusRequester(mainRowRequesters.getValue(SettingsSection.WALLPAPERS)),
                                    onClick = {
                                        scope.launch {
                                            savedWallpapers = withContext(Dispatchers.IO) {
                                                WallpaperStorage.listSaved(context)
                                            }
                                        }
                                        lastMainSection = SettingsSection.WALLPAPERS
                                        activeSection = SettingsSection.WALLPAPERS
                                    }
                                )

                                SettingsMenuRow(
                                    title = "Clima y unidades",
                                    subtitle = "${draft.weatherCity.ifBlank { "Automático por IP" }} • ${if (draft.useFahrenheit) "Fahrenheit (°F)" else "Celsius (°C)"}",
                                    modifier = Modifier.focusRequester(mainRowRequesters.getValue(SettingsSection.WEATHER)),
                                    onClick = {
                                        lastMainSection = SettingsSection.WEATHER
                                        activeSection = SettingsSection.WEATHER
                                    }
                                )

                                SettingsMenuRow(
                                    title = "Aplicaciones ocultas",
                                    subtitle = when (draft.hiddenPackages.size) {
                                        0 -> "Ninguna aplicación oculta"
                                        1 -> "1 aplicación oculta en el cajón"
                                        else -> "${draft.hiddenPackages.size} aplicaciones ocultas en el cajón"
                                    },
                                    modifier = Modifier.focusRequester(mainRowRequesters.getValue(SettingsSection.HIDDEN_APPS)),
                                    onClick = {
                                        lastMainSection = SettingsSection.HIDDEN_APPS
                                        activeSection = SettingsSection.HIDDEN_APPS
                                    }
                                )

                                SettingsMenuRow(
                                    title = "Establecer como Launcher predeterminado",
                                    subtitle = "Abrir la configuración de pantalla principal de Android",
                                    onClick = {
                                        if (!AppRepository.openDefaultLauncherSettings(context)) {
                                            localFeedback = "Este dispositivo no expone el selector de launcher desde Ajustes"
                                        }
                                    }
                                )

                                SettingsMenuRow(
                                    title = when {
                                        isCheckingUpdate -> "Buscando actualizaciones..."
                                        updateInfo != null -> "Instalar actualización ${updateInfo!!.tagName}"
                                        else -> "Buscar actualización"
                                    },
                                    subtitle = when {
                                        updateInfo != null -> "Tocá para descargar e instalar desde GitHub Releases"
                                        else -> "Versión actual: ${AppUpdateInstaller.currentVersionName(context)}"
                                    },
                                    onClick = {
                                        if (isCheckingUpdate) return@SettingsMenuRow
                                        val pending = updateInfo
                                        if (pending != null) {
                                            isCheckingUpdate = true
                                            localFeedback = "Descargando ${pending.tagName}..."
                                            scope.launch {
                                                val err = AppUpdateInstaller.downloadAndInstall(context, pending)
                                                isCheckingUpdate = false
                                                localFeedback = err ?: "Instalador abierto para ${pending.tagName}"
                                            }
                                        } else {
                                            isCheckingUpdate = true
                                            localFeedback = "Consultando GitHub Releases..."
                                            scope.launch {
                                                when (val res = AppUpdateInstaller.checkForUpdate(context)) {
                                                    is AppUpdateCheckResult.Available -> {
                                                        updateInfo = res.info
                                                        localFeedback = "¡Hay versión nueva (${res.info.tagName})! Tocá de nuevo para instalar."
                                                    }
                                                    is AppUpdateCheckResult.UpToDate -> {
                                                        localFeedback = "Ya tenés la última versión instalada ✓"
                                                    }
                                                    is AppUpdateCheckResult.Error -> {
                                                        localFeedback = res.message
                                                    }
                                                }
                                                isCheckingUpdate = false
                                            }
                                        }
                                    }
                                )
                            }

                            localFeedback?.let {
                                Text(text = it, color = Color(0xFFFFD54F), fontSize = 12.sp)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChipTv("Cancelar", false, onClick = onDismiss)
                                Spacer(modifier = Modifier.width(10.dp))
                                FilterChipTv("Guardar", true) { onSave(draft) }
                            }
                        }

                        SettingsSection.WALLHAVEN -> {
                            SubmenuHeader(
                                title = "Wallhaven y rotación",
                                onBack = { activeSection = SettingsSection.MAIN }
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                wallhavenStatusMessage?.let {
                                    Text(text = "Estado actual: $it", color = Color(0xFFFFD54F), fontSize = 12.sp)
                                }

                                SettingsMenuRow(
                                    title = "Búsqueda",
                                    subtitle = draft.wallhavenQuery.ifBlank { "Todos los fondos (sin filtro)" },
                                    modifier = Modifier.focusRequester(subSectionInitialFocus),
                                    onClick = { activeTextPrompt = TextFieldPrompt.WALLHAVEN_QUERY }
                                )

                                SectionLabel("Ordenamiento")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VALID_WALLHAVEN_SORTINGS.forEach { (key, label) ->
                                        FilterChipTv(label, draft.wallhavenSorting == key) {
                                            draft = draft.copy(wallhavenSorting = key)
                                        }
                                    }
                                }

                                SectionLabel("Resolución mínima")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VALID_WALLHAVEN_RESOLUTIONS.forEach { (res, label) ->
                                        FilterChipTv(label, draft.wallhavenMinResolution == res) {
                                            draft = draft.copy(wallhavenMinResolution = res)
                                        }
                                    }
                                }

                                SectionLabel("Rotación automática")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VALID_ROTATE_INTERVALS.forEach { (minutes, label) ->
                                        FilterChipTv(label, draft.autoRotateMinutes == minutes) {
                                            draft = draft.copy(autoRotateMinutes = minutes)
                                        }
                                    }
                                }

                                SettingsMenuRow(
                                    title = "Wallhaven API Key (opcional)",
                                    subtitle = if (draft.wallhavenApiKey.isBlank()) {
                                        "Sin configurar"
                                    } else {
                                        "Configurada (••••${draft.wallhavenApiKey.takeLast(4)})"
                                    },
                                    onClick = { activeTextPrompt = TextFieldPrompt.WALLHAVEN_API_KEY }
                                )
                            }
                        }

                        SettingsSection.WALLPAPERS -> {
                            SubmenuHeader(
                                title = "Fondos locales y por defecto",
                                onBack = { activeSection = SettingsSection.MAIN }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(width = 144.dp, height = 81.dp)
                                ) {
                                    if (draft.defaultWallpaperUri.isNotBlank()) {
                                        val previewRequest = remember(draft.defaultWallpaperUri) {
                                            ImageRequest.Builder(context)
                                                .data(Uri.parse(draft.defaultWallpaperUri))
                                                .size(288, 162)
                                                .crossfade(false)
                                                .build()
                                        }
                                        AsyncImage(
                                            model = previewRequest,
                                            contentDescription = "Vista previa fondo por defecto",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("Ninguno", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Se muestra al iniciar o sin conexión",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChipTv(
                                            label = if (isImporting) "Importando..." else "Importar archivo",
                                            selected = true,
                                            enabled = !isImporting,
                                            modifier = Modifier.focusRequester(subSectionInitialFocus)
                                        ) {
                                            val launched = runCatching {
                                                wallpaperPicker.launch(arrayOf("image/*"))
                                            }.isSuccess
                                            if (!launched) {
                                                localFeedback = "No hay selector de archivos disponible en este TV"
                                            }
                                        }
                                        if (draft.defaultWallpaperUri.isNotBlank()) {
                                            FilterChipTv("Quitar por defecto", false) {
                                                draft = draft.copy(defaultWallpaperUri = "")
                                                localFeedback = "Fondo por defecto quitado (guardá para aplicar)"
                                            }
                                        }
                                    }
                                }
                            }

                            localFeedback?.let {
                                Text(text = it, color = Color(0xFFFFD54F), fontSize = 12.sp)
                            }

                            SectionLabel("Fondos guardados (${savedWallpapers.size})")

                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (savedWallpapers.isEmpty()) {
                                    Text(
                                        text = "Todavía no hay fondos guardados. Podés importar uno o guardar desde el Modo Galería.",
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 12.sp
                                    )
                                } else {
                                    savedWallpapers.forEach { file ->
                                        SavedWallpaperRow(
                                            file = file,
                                            isCurrentDefault = draft.defaultWallpaperUri == Uri.fromFile(file).toString(),
                                            onSelect = {
                                                draft = draft.copy(defaultWallpaperUri = Uri.fromFile(file).toString())
                                                localFeedback = "Fondo seleccionado (guardá para confirmar)"
                                            },
                                            onDelete = {
                                                val fileUri = Uri.fromFile(file).toString()
                                                scope.launch {
                                                    val deleted = withContext(Dispatchers.IO) {
                                                        WallpaperStorage.delete(context, file)
                                                    }
                                                    if (deleted) {
                                                        if (draft.defaultWallpaperUri == fileUri) {
                                                            draft = draft.copy(defaultWallpaperUri = "")
                                                        }
                                                        savedWallpapers = withContext(Dispatchers.IO) {
                                                            WallpaperStorage.listSaved(context)
                                                        }
                                                        localFeedback = "Fondo eliminado"
                                                    } else {
                                                        localFeedback = "No se pudo eliminar el archivo"
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        SettingsSection.WEATHER -> {
                            SubmenuHeader(
                                title = "Clima y unidades",
                                onBack = { activeSection = SettingsSection.MAIN }
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SettingsMenuRow(
                                    title = "Ciudad (wttr.in)",
                                    subtitle = draft.weatherCity.ifBlank { "Detección automática por IP" },
                                    modifier = Modifier.focusRequester(subSectionInitialFocus),
                                    onClick = { activeTextPrompt = TextFieldPrompt.WEATHER_CITY }
                                )

                                if (draft.weatherCity.isNotBlank()) {
                                    FilterChipTv("Usar detección automática por IP", false) {
                                        draft = draft.copy(weatherCity = "")
                                    }
                                }

                                SectionLabel("Unidades de temperatura y viento")
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilterChipTv("Celsius (°C / km/h)", !draft.useFahrenheit) {
                                        draft = draft.copy(useFahrenheit = false)
                                    }
                                    FilterChipTv("Fahrenheit (°F / mph)", draft.useFahrenheit) {
                                        draft = draft.copy(useFahrenheit = true)
                                    }
                                }
                            }
                        }

                        SettingsSection.HIDDEN_APPS -> {
                            SubmenuHeader(
                                title = "Aplicaciones ocultas",
                                onBack = { activeSection = SettingsSection.MAIN }
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (draft.hiddenPackages.isEmpty()) {
                                    Text(
                                        text = "No hay aplicaciones ocultas. Para ocultar una app del cajón, mantené presionado OK o pulsá Menú sobre ella.",
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 13.sp
                                    )
                                    FilterChipTv(
                                        label = "Volver",
                                        selected = true,
                                        modifier = Modifier.focusRequester(subSectionInitialFocus)
                                    ) { activeSection = SettingsSection.MAIN }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        FilterChipTv(
                                            label = "Restaurar todas",
                                            selected = false,
                                            modifier = Modifier.focusRequester(subSectionInitialFocus)
                                        ) {
                                            draft = draft.copy(hiddenPackages = emptySet())
                                        }
                                    }

                                    draft.hiddenPackages.sorted().forEach { pkg ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.05f))
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = appLabelByPkg[pkg] ?: pkg,
                                                    color = Color.White,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = pkg,
                                                    color = Color.White.copy(alpha = 0.5f),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            FilterChipTv("Mostrar", true) {
                                                draft = draft.copy(hiddenPackages = draft.hiddenPackages - pkg)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Subdiálogo dedicado para edición de texto (evita abrir el teclado al navegar por Ajustes)
    activeTextPrompt?.let { prompt ->
        val (title, hint, initialValue) = when (prompt) {
            TextFieldPrompt.WALLHAVEN_QUERY -> Triple(
                "Búsqueda en Wallhaven",
                "Vacío = todos los fondos (ej: minimalism, dark)",
                draft.wallhavenQuery
            )
            TextFieldPrompt.WALLHAVEN_API_KEY -> Triple(
                "Wallhaven API Key",
                "Pegá tu API Key (vacío para quitar)",
                draft.wallhavenApiKey
            )
            TextFieldPrompt.WEATHER_CITY -> Triple(
                "Ciudad para wttr.in",
                "Ej: Salta, Buenos Aires (vacío = automático)",
                draft.weatherCity
            )
        }
        TextInputDialog(
            title = title,
            placeholder = hint,
            initialValue = initialValue,
            onDismiss = { activeTextPrompt = null },
            onConfirm = { newValue ->
                val clean = newValue.trim()
                draft = when (prompt) {
                    TextFieldPrompt.WALLHAVEN_QUERY -> draft.copy(wallhavenQuery = clean)
                    TextFieldPrompt.WALLHAVEN_API_KEY -> draft.copy(wallhavenApiKey = clean)
                    TextFieldPrompt.WEATHER_CITY -> draft.copy(weatherCity = clean)
                }
                activeTextPrompt = null
            }
        )
    }
}
