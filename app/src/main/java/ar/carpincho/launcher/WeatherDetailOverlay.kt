package ar.carpincho.launcher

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun WeatherDetailOverlay(
    weather: WeatherState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { closeFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.84f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color(0xFF12141C),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .padding(vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = weatherIconForCode(
                                    weather.weatherCode,
                                    isNightNow(weather.today?.sunrise.orEmpty(), weather.today?.sunset.orEmpty())
                                ),
                                contentDescription = weather.description,
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "${weather.city} • ${weather.temp}",
                                    color = Color.White,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (weather.feelsLike != "--") {
                                        "${weather.description} • Sensación ${weather.feelsLike}"
                                    } else {
                                        weather.description
                                    },
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChipTv(
                                label = if (weather.isLoading) "Actualizando..." else "Actualizar",
                                selected = false,
                                enabled = !weather.isLoading,
                                onClick = onRefresh
                            )
                            FilterChipTv(
                                label = "Cerrar",
                                selected = true,
                                modifier = Modifier.focusRequester(closeFocus),
                                onClick = onDismiss
                            )
                        }
                    }

                    weather.errorMessage?.let { err ->
                        Surface(
                            color = Color(0xFF3A1E24),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No se pudo actualizar el clima: $err",
                                color = Color(0xFFFFB4AB),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        WeatherMetricItem("Humedad", weather.humidity)
                        WeatherMetricItem("Viento", weather.wind)
                        WeatherMetricItem("Presión", weather.pressure)
                        WeatherMetricItem("Visibilidad", weather.visibility)
                        WeatherMetricItem("UV", weather.uvIndex)
                        WeatherMetricItem("Nubosidad", weather.cloudCover)
                        WeatherMetricItem("Precip.", weather.precipMm)
                    }

                    if (weather.today != null || weather.tomorrow != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            weather.today?.let { day ->
                                DayForecastCard(day = day, modifier = Modifier.weight(1f))
                            }
                            weather.tomorrow?.let { day ->
                                DayForecastCard(day = day, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WeatherMetricItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun DayForecastCard(day: DayForecast, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${day.label} (${day.date})",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Máx ${day.maxTemp}  •  Mín ${day.minTemp}",
                color = Color(0xFFFFD54F),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = "☀ ${day.sunrise} / ${day.sunset}  •  🌙 ${day.moonPhase}",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        val slots = day.hourly.filter { it.hour in listOf("06h", "09h", "12h", "15h", "18h", "21h") }
            .ifEmpty { day.hourly.take(6) }
        if (slots.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                slots.forEach { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = h.hour, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                        Spacer(modifier = Modifier.height(3.dp))
                        Icon(
                            imageVector = weatherIconForCode(h.weatherCode),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(text = h.temp, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(text = "💧${h.chanceOfRain}", color = Color(0xFF7CC6FE), fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
