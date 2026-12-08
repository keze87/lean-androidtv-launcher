package ar.carpincho.launcher

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherApiParsingTest {
    @Test
    fun `wallhaven json parses and deduplicates items`() {
        val json = """
            {
              "data": [
                {"id": "1", "path": "https://w.wallhaven.cc/1.jpg", "resolution": "3840x2160"},
                {"id": "2", "path": "https://w.wallhaven.cc/1.jpg", "resolution": "3840x2160"},
                {"id": "3", "path": "", "resolution": "1920x1080"},
                {"id": "4", "path": "https://w.wallhaven.cc/4.png", "resolution": "1920x1080"}
              ]
            }
        """.trimIndent()

        val result = LauncherApi.parseWallhavenJson(json)
        assertTrue(result is WallhavenResult.Success)
        val items = (result as WallhavenResult.Success).items
        assertEquals(2, items.size)
        assertEquals("1", items[0].id)
        assertEquals("4", items[1].id)
    }

    @Test
    fun `wallhaven empty data returns Empty instead of Error`() {
        assertEquals(WallhavenResult.Empty, LauncherApi.parseWallhavenJson("""{"data": []}"""))
    }

    @Test
    fun `wallhaven malformed json returns non-retryable Error`() {
        val result = LauncherApi.parseWallhavenJson("{broken")
        assertTrue(result is WallhavenResult.Error && !result.retryable)
    }

    @Test
    fun `wttr json handles metric and imperial units without duplicating humidity`() {
        val json = """
            {
              "current_condition": [{
                "temp_C": "22", "temp_F": "72",
                "FeelsLikeC": "21", "FeelsLikeF": "70",
                "humidity": "60",
                "weatherCode": "113",
                "windspeedKmph": "15", "windspeedMiles": "9", "winddir16Point": "SE",
                "pressure": "1015",
                "visibility": "10", "visibilityMiles": "6",
                "uvIndex": "5", "cloudcover": "10", "precipMM": "0.0",
                "lang_es": [{"value": "Despejado"}]
              }],
              "nearest_area": [{"areaName": [{"value": "Metán"}]}],
              "weather": [{
                "date": "2026-11-29",
                "maxtempC": "28", "mintempC": "14",
                "maxtempF": "82", "mintempF": "57",
                "astronomy": [{"sunrise": "06:20 AM", "sunset": "07:55 PM", "moon_phase": "Full Moon"}],
                "hourly": [{"time": "600", "tempC": "16", "tempF": "61", "chanceofrain": "5", "weatherCode": "116"}]
              }]
            }
        """.trimIndent()

        val metric = LauncherApi.parseWeatherJson(json, "", useFahrenheit = false)
        assertEquals("22°C", metric.temp)
        assertEquals("Metán", metric.city)
        assertEquals("Despejado", metric.description) // Sin humedad duplicada
        assertEquals("60%", metric.humidity)
        assertEquals("15 km/h SE", metric.wind)
        assertEquals("10 km", metric.visibility)
        assertEquals("06h", metric.today?.hourly?.firstOrNull()?.hour)
        assertNull(metric.errorMessage)

        val imperial = LauncherApi.parseWeatherJson(json, "-25.49,-64.97", useFahrenheit = true)
        assertEquals("72°F", imperial.temp)
        assertEquals("Metán", imperial.city)
        assertEquals("9 mph SE", imperial.wind)
        assertEquals("6 mi", imperial.visibility)
    }

    @Test
    fun `prioriza nearest_area sobre coordenadas o ciudad guardada con fallback seguro`() {
        val withArea = """{"current_condition": [{"temp_C": "20"}], "nearest_area": [{"areaName": [{"value": "San Justo"}]}]}"""
        assertEquals("San Justo", LauncherApi.parseWeatherJson(withArea, "Buenos Aires", useFahrenheit = false).city)

        val withoutArea = """{"current_condition": [{"temp_C": "20"}]}"""
        assertEquals("Salta", LauncherApi.parseWeatherJson(withoutArea, "Salta", useFahrenheit = false).city)
    }

    @Test
    fun `wttr missing fields never produce broken units or invented data`() {
        val json = """{"current_condition": [{"weatherCode": "invalid"}]}"""
        val state = LauncherApi.parseWeatherJson(json, "", useFahrenheit = false)
        assertEquals("--°", state.temp)
        assertEquals("--", state.feelsLike)
        assertEquals("--", state.precipMm)
        assertEquals("--", state.wind)
        assertNull(state.today)
    }

    @Test
    fun `weather icon mapping covers sun, cloud, storm and rain`() {
        assertEquals(Icons.Rounded.WbSunny, weatherIconForCode(113))
        assertEquals(Icons.Rounded.Cloud, weatherIconForCode(119))
        assertEquals(Icons.Rounded.Thunderstorm, weatherIconForCode(386))
        assertEquals(Icons.Rounded.WaterDrop, weatherIconForCode(296))
        assertNotNull(LauncherApi.buildWeatherUrl("San Miguel de Tucumán"))
    }

    @Test
    fun `wallhaven url omits q parameter when query is blank`() {
        val allUrl = LauncherApi.buildWallhavenUrl("", "toplist", "1920x1080", "")
        assertTrue(!allUrl.contains("q="))
        assertTrue(allUrl.contains("sorting=toplist"))

        val filteredUrl = LauncherApi.buildWallhavenUrl("dark space", "random", "3840x2160", "abc")
        assertTrue(filteredUrl.contains("q=dark+space&"))
        assertTrue(filteredUrl.contains("apikey=abc"))
    }
}