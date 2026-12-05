package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import ovh.gabrielhuav.pow.features.streetfighter.data.SfComboAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SfEtiquetasDeAccionTest {

    @Test
    fun `las etiquetas en espanol siguen igual que antes`() {
        // De sus palabras salen el color del chip y el botón que se ilumina (también en Android).
        assertEquals("PUÑO LIGERO (X)", etiquetaDeAccion(SfComboAction.LIGHT_PUNCH, "es"))
        assertEquals("AGARRE (R1, PEGADO)", etiquetaDeAccion(SfComboAction.GRAB, "es"))
        assertEquals("TRAS EL DASH, SOSTÉN → (CORRER)", etiquetaDeAccion(SfComboAction.RUN, "es"))
        assertEquals("BARRIDA: ↓ ← + PATADA (A)", etiquetaDeAccion(SfComboAction.SWEEP, "es"))
    }

    @Test
    fun `cada paso ilumina el mismo boton en espanol y en ingles`() {
        for (accion in SfComboAction.entries) {
            val es = etiquetaDeAccion(accion, "es")
            val en = etiquetaDeAccion(accion, "en")
            assertEquals(botonDeEtiqueta(es), botonDeEtiqueta(en), "$accion: «$es» vs «$en»")
        }
    }

    @Test
    fun `cada paso pide el mismo gesto de joystick en espanol y en ingles`() {
        for (accion in SfComboAction.entries) {
            val es = etiquetaDeAccion(accion, "es")
            val en = etiquetaDeAccion(accion, "en")
            assertEquals(gestoDeEtiqueta(es), gestoDeEtiqueta(en), "$accion: «$es» vs «$en»")
        }
    }

    @Test
    fun `el derribo con poder va a R3 y el agarre a R1 en los dos idiomas`() {
        // "POWER THROW" contiene "THROW": si el orden de las reglas se invierte, R3 caería en R1.
        for (idioma in listOf("es", "en")) {
            assertEquals("R3", botonDeEtiqueta(etiquetaDeAccion(SfComboAction.POWER_THROW, idioma)))
            assertEquals("R1", botonDeEtiqueta(etiquetaDeAccion(SfComboAction.GRAB, idioma)))
        }
    }

    @Test
    fun `las etiquetas en ingles no llevan palabras en espanol`() {
        val espanol = listOf(
            "PUÑO", "PATADA", "SALTA", "DOBLE", "AGARRE", "BURLA", "CONTRAATAQUE", "DERRIBO",
            "MEDIDOR", "AGACHARSE", "CAMINAR", "TRAS ", "MANTENER", "CORRE", "PULSA", "BARRIDA",
            "SÚPER", "PEGADO",
        )
        for (accion in SfComboAction.entries) {
            val en = etiquetaDeAccion(accion, "en")
            assertTrue(espanol.none { en.contains(it) }, "$accion: «$en»")
        }
    }

    @Test
    fun `solo el ingles cambia la etiqueta y cualquier otro idioma usa espanol`() {
        for (accion in SfComboAction.entries) {
            assertEquals(etiquetaDeAccion(accion, "es"), etiquetaDeAccion(accion, "fr"))
            assertEquals(etiquetaDeAccion(accion, "en"), etiquetaDeAccion(accion, "en-US"))
        }
    }
}
