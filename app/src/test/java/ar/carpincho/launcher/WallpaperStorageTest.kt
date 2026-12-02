package ar.carpincho.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperStorageTest {
    @Test
    fun `wallpaper extension ignores query and fragment suffix`() {
        assertEquals("jpg", wallpaperFileExtension("https://example.com/wallpaper.jpg?size=large#top"))
    }

    @Test
    fun `wallpaper extension is normalized to lowercase`() {
        assertEquals("png", wallpaperFileExtension("https://example.com/wallpaper.PNG"))
        assertEquals("webp", wallpaperFileExtension("https://example.com/wallpaper.WeBp"))
    }

    @Test
    fun `unknown wallpaper extension defaults to jpg`() {
        assertEquals("jpg", wallpaperFileExtension("https://example.com/wallpaper.gif"))
    }

    @Test
    fun `mime type mapping handles standard image formats`() {
        assertEquals("jpg", extensionFromMimeType("image/jpeg"))
        assertEquals("png", extensionFromMimeType("image/png; charset=utf-8"))
        assertEquals("webp", extensionFromMimeType("image/webp"))
        assertNull(extensionFromMimeType("application/pdf"))
    }

    @Test
    fun `deterministic filename avoids collisions for different urls`() {
        val a = deterministicWallpaperFilename("https://w.wallhaven.cc/full/aa/wallhaven-aa1111.jpg", "jpg")
        val b = deterministicWallpaperFilename("https://w.wallhaven.cc/full/aa/wallhaven-aa2222.jpg", "jpg")
        assertNotEquals(a, b)
        assertEquals(a, deterministicWallpaperFilename("https://w.wallhaven.cc/full/aa/wallhaven-aa1111.jpg", "jpg"))
    }
}
