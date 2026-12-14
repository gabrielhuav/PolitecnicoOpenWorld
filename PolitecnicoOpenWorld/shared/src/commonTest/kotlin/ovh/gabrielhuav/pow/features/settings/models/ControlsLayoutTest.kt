package ovh.gabrielhuav.pow.features.settings.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regresión del editor de controles: acotado de valores, guardado/lectura y diseños importados. */
class ControlsLayoutTest {

    @Test
    fun laDisposicionDeFabricaSeReconoce() {
        assertTrue(ControlsLayout().isDefault)
        assertFalse(ControlsLayout(movement = ControlSlotLayout(offsetXDp = 4f)).isDefault)
    }

    @Test
    fun clampedAcotaDesplazamientoEscalaYOpacidad() {
        val extremo = ControlSlotLayout(offsetXDp = 1000f, offsetYDp = -1000f, scale = 9f, opacity = 0f).clamped()

        assertEquals(CONTROL_OFFSET_MAX_DP, extremo.offsetXDp)
        assertEquals(-CONTROL_OFFSET_MAX_DP, extremo.offsetYDp)
        assertEquals(CONTROL_SLOT_SCALE_MAX, extremo.scale)
        assertEquals(CONTROL_OPACITY_MIN, extremo.opacity)
    }

    @Test
    fun clampedConservaLosValoresValidos() {
        val valido = ControlSlotLayout(offsetXDp = 12f, offsetYDp = -8f, scale = 1.2f, opacity = 0.7f)
        assertEquals(valido, valido.clamped())
    }

    @Test
    fun codificarYDecodificarConservaLaDisposicion() {
        val layout = ControlsLayout(
            movement = ControlSlotLayout(offsetXDp = 10f, scale = 1.2f),
            actions = ControlSlotLayout(offsetYDp = -20f, opacity = 0.5f),
        )
        assertEquals(layout, ControlsLayout.decode(layout.encode()))
    }

    @Test
    fun decodeConTextoVacioOIlegibleDevuelveLaDeFabrica() {
        assertEquals(ControlsLayout(), ControlsLayout.decode(""))
        assertEquals(ControlsLayout(), ControlsLayout.decode("   "))
        assertEquals(ControlsLayout(), ControlsLayout.decode("esto no es json"))
    }

    @Test
    fun tryDecodeRechazaVacioDemasiadoLargoOInvalido() {
        assertNull(ControlsLayout.tryDecode(""))
        assertNull(ControlsLayout.tryDecode("   "))
        assertNull(ControlsLayout.tryDecode("x".repeat(ControlsLayout.IMPORT_MAX_CHARS + 1)))
        assertNull(ControlsLayout.tryDecode("esto no es json"))
    }

    @Test
    fun tryDecodeRechazaVersionesDesconocidas() {
        assertNull(ControlsLayout.tryDecode("""{"version":2}"""))
    }

    @Test
    fun tryDecodeAceptaUnDisenoValidoYLoAcota() {
        val importado = ControlsLayout.tryDecode("""{"version":1,"movement":{"offsetXDp":500.0,"scale":0.1}}""")

        assertNotNull(importado)
        assertEquals(CONTROL_OFFSET_MAX_DP, importado.movement.offsetXDp)
        assertEquals(CONTROL_SLOT_SCALE_MIN, importado.movement.scale)
    }

    @Test
    fun tryDecodeRoundTripConLoQueExportaEncode() {
        val layout = ControlsLayout(actions = ControlSlotLayout(offsetXDp = -15f, scale = 1.1f))
        assertEquals(layout, ControlsLayout.tryDecode(layout.encode()))
    }
}
