package ovh.gabrielhuav.pow.domain.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 🍏 En iOS todos los peleadores están disponibles desde el inicio (decisión del dueño,
 * 2026-11-29, primera versión de la App Store); en Android se siguen ganando en el Arcade.
 */
class PeleadoresDesbloqueadosTest {

    @Test
    fun `en ios todos los peleadores estan disponibles desde el inicio`() {
        assertTrue(todosLosPeleadoresDesbloqueados(PowPlataforma.IOS))
    }

    @Test
    fun `en android los peleadores se siguen ganando en el arcade`() {
        assertFalse(todosLosPeleadoresDesbloqueados(PowPlataforma.ANDROID))
    }
}
