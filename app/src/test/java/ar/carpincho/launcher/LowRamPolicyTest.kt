/**
 * Qué hace: Pruebas TDD de presupuesto de memoria Coil según RAM del dispositivo en TV-Launcher.
 * Cómo se usa: Ejecutar con ./gradlew testDebugUnitTest.
 */
package ar.carpincho.launcher

import org.junit.Assert.assertTrue
import org.junit.Test

class LowRamPolicyTest {

    @Test
    fun `calcCoilMemoryPercent reduce el porcentaje en Android TV de baja RAM`() {
        val normal = calcCoilMemoryPercent(isLowRam = false)
        val lowRam = calcCoilMemoryPercent(isLowRam = true)

        assertTrue("lowRam=$lowRam debe ser menor que normal=$normal", lowRam < normal)
        assertTrue(lowRam >= 0.08)
    }
}
