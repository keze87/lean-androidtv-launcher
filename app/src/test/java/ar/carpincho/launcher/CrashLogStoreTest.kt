/**
 * Qué hace: Pruebas TDD del log local rotado de errores no fatales en TV-Launcher.
 * Cómo se usa: Ejecutar con ./gradlew testDebugUnitTest.
 */
package ar.carpincho.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashLogStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `registra tag, mensaje y stacktrace en el archivo actual`() {
        val store = CrashLogStore(tmp.newFolder("logs"))

        store.record("wttr", IllegalStateException("boom"), nowMs = 1_000L)

        val text = store.readAll()
        assertTrue(text.contains("wttr"))
        assertTrue(text.contains("IllegalStateException"))
        assertTrue(text.contains("boom"))
    }

    @Test
    fun `rota archivos sin superar maxFiles y conserva lo mas reciente`() {
        val dir = tmp.newFolder("rot")
        val store = CrashLogStore(dir, maxBytes = 300L, maxFiles = 3)

        repeat(40) { i -> store.record("tag", RuntimeException("error-$i"), nowMs = i.toLong()) }

        assertTrue("No debe haber más de maxFiles archivos", dir.listFiles().orEmpty().size <= 3)
        assertTrue("Lo último debe estar disponible", store.readAll().contains("error-39"))
        assertEquals(false, store.readAll().contains("error-0\n"))
    }
}
