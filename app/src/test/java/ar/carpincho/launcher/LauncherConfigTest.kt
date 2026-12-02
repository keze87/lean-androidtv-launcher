package ar.carpincho.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherConfigTest {
    @Test
    fun `normalizeFavorites always keeps four slots without duplicates`() {
        assertEquals(
            listOf("a", "b", "", ""),
            normalizeFavorites(listOf(" a ", "b", "a"))
        )
        assertEquals(
            listOf("a", "b", "c", "d"),
            normalizeFavorites(listOf("a", "b", "c", "d", "e"))
        )
    }

    @Test
    fun `assignFavoriteSlot moves existing package without duplicating`() {
        val initial = listOf("app.one", "app.two", "", "app.four")
        val updated = assignFavoriteSlot(initial, slotIndex = 2, packageName = "app.one")
        assertEquals(listOf("", "app.two", "app.one", "app.four"), updated)
    }

    @Test
    fun `clearFavoriteSlot empties only target slot`() {
        val initial = listOf("app.one", "app.two", "app.three", "app.four")
        assertEquals(
            listOf("app.one", "", "app.three", "app.four"),
            clearFavoriteSlot(initial, 1)
        )
    }

    @Test
    fun `rotate interval normalization allows disabled and clamps bounds`() {
        assertEquals(0, normalizeRotateMinutes(0))
        assertEquals(DEFAULT_AUTO_ROTATE_MINUTES, normalizeRotateMinutes(-5))
        assertEquals(1440, normalizeRotateMinutes(5000))
        assertEquals(15, normalizeRotateMinutes(15))
    }

    @Test
    fun `invalid sorting and resolution fall back to safe defaults`() {
        assertEquals(DEFAULT_WALLHAVEN_SORTING, normalizeWallhavenSorting("invalid"))
        assertEquals(DEFAULT_WALLHAVEN_MIN_RESOLUTION, normalizeWallhavenResolution("800x600"))
    }
}