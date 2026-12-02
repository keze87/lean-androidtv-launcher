package ar.carpincho.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherBackActionTest {
    @Test
    fun `back on home is consumed without an action`() {
        assertEquals(
            LauncherBackAction.NONE,
            launcherBackAction(
                showSettings = false,
                pickingForSlot = false,
                isGalleryMode = false,
                currentPage = 0
            )
        )
    }

    @Test
    fun `back closes innermost overlay first and returns drawer to home`() {
        assertEquals(
            LauncherBackAction.CLOSE_WEATHER_DETAIL,
            launcherBackAction(
                showSettings = true,
                pickingForSlot = true,
                isGalleryMode = true,
                currentPage = 1,
                showWeatherDetail = true,
                showAppActions = true
            )
        )
        assertEquals(
            LauncherBackAction.CLOSE_APP_ACTIONS,
            launcherBackAction(
                showSettings = true,
                pickingForSlot = true,
                isGalleryMode = true,
                currentPage = 1,
                showWeatherDetail = false,
                showAppActions = true
            )
        )
        assertEquals(LauncherBackAction.CLOSE_SETTINGS, launcherBackAction(true, true, true, 1))
        assertEquals(LauncherBackAction.CLOSE_SLOT_PICKER, launcherBackAction(false, true, true, 1))
        assertEquals(LauncherBackAction.CLOSE_GALLERY, launcherBackAction(false, false, true, 1))
        assertEquals(LauncherBackAction.RETURN_HOME, launcherBackAction(false, false, false, 1))
    }
}
