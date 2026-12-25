/**
 * Qué hace: Pruebas unitarias TDD para la política de auto-actualización desde GitHub Releases.
 * Cómo se usa: ./gradlew testDebugUnitTest --tests "*AppUpdatePolicyTest"
 */
package ar.carpincho.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    @Test
    fun `compareSemver ordena correctamente versiones con y sin prefijo v`() {
        assertTrue(AppUpdatePolicy.compareVersion("v0.0.4", "v0.0.3") > 0)
        assertTrue(AppUpdatePolicy.compareVersion("v0.1.0", "0.0.9") > 0)
        assertEquals(0, AppUpdatePolicy.compareVersion("v0.0.3", "0.0.3"))
        assertTrue(AppUpdatePolicy.compareVersion("v0.0.2", "v0.0.3") < 0)
        assertTrue(AppUpdatePolicy.compareVersion("v1.0.0", "26.12.03-1430") > 0)
    }

    @Test
    fun `parseLatestRelease elige el release no-draft mas nuevo con asset apk`() {
        val json = """
            [
              {
                "tag_name": "v0.0.5",
                "draft": true,
                "prerelease": true,
                "body": "Borrador",
                "assets": [{"name": "TV-Launcher-v0.0.5.apk", "browser_download_url": "https://example.com/v0.0.5.apk"}]
              },
              {
                "tag_name": "v0.0.4",
                "draft": false,
                "prerelease": true,
                "body": "Notas de la v0.0.4",
                "assets": [{"name": "TV-Launcher-v0.0.4.apk", "browser_download_url": "https://example.com/v0.0.4.apk"}]
              },
              {
                "tag_name": "v0.0.3",
                "draft": false,
                "prerelease": true,
                "body": "Actual",
                "assets": [{"name": "TV-Launcher-v0.0.3.apk", "browser_download_url": "https://example.com/v0.0.3.apk"}]
              }
            ]
        """.trimIndent()

        val info = AppUpdatePolicy.parseLatestRelease(json, currentVersion = "v0.0.3")
        assertNotNull(info)
        assertEquals("v0.0.4", info!!.tagName)
        assertEquals("https://example.com/v0.0.4.apk", info.apkUrl)
        assertEquals("TV-Launcher-v0.0.4.apk", info.assetName)
        assertEquals("Notas de la v0.0.4", info.releaseNotes)
    }

    @Test
    fun `parseLatestRelease devuelve null si ya esta en la ultima version o no hay apk`() {
        val sameVersionJson = """
            [
              {
                "tag_name": "v0.0.3",
                "draft": false,
                "prerelease": true,
                "assets": [{"name": "app.apk", "browser_download_url": "https://example.com/app.apk"}]
              }
            ]
        """.trimIndent()
        assertNull(AppUpdatePolicy.parseLatestRelease(sameVersionJson, currentVersion = "v0.0.3"))

        val noApkJson = """
            [
              {
                "tag_name": "v0.0.9",
                "draft": false,
                "prerelease": false,
                "assets": [{"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"}]
              }
            ]
        """.trimIndent()
        assertNull(AppUpdatePolicy.parseLatestRelease(noApkJson, currentVersion = "v0.0.3"))
        assertNull(AppUpdatePolicy.parseLatestRelease("no es json", currentVersion = "v0.0.3"))
    }
}
