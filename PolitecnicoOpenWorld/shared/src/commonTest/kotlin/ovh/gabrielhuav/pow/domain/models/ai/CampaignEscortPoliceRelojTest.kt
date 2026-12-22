package ovh.gabrielhuav.pow.domain.models.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Regresión de D-02 (CAMPAIGN/05): la escolta de la Misión 1 debe usar UN SOLO reloj.
 *
 * Antes `spawn` tomaba la hora de un reloj monótono propio (milisegundos desde que se cargó la clase)
 * y `tick` recibía la hora del sistema (milisegundos desde 1970). La resta salía enorme, la rampa de
 * [CampaignEscortPolice.CLOSE_IN_MS] no existía y los policías iban a contacto desde el primer tick.
 * Estos tests pasan horas del sistema reales, como hace el mundo abierto.
 */
class CampaignEscortPoliceRelojTest {

    // Hora del sistema de una partida real (2026-12-19). Lo importante es que es enorme.
    private val ahora = 1_797_710_400_000L
    private val jugadorLat = 19.5
    private val jugadorLon = -99.14

    // Prankedy a ~25 m de los policías (0,00023 grados): más cerca que FOLLOW_DISTANCE (~45 m) y más lejos
    // que el contacto (~3 m). Los policías aparecen ~55 m DETRÁS (al oeste) del jugador; Prankedy, a ~33 m.
    // La distancia que guardan baja de 0,0004 a 0,00003 grados en CLOSE_IN_MS: cruza los ~25 m hacia los 32 s.
    private val prankedyLat = jugadorLat
    private val prankedyLon = jugadorLon - 0.0003

    private fun escoltaRecienCreada(): CampaignEscortPolice =
        CampaignEscortPolice().apply { spawn(jugadorLat, jugadorLon, now = ahora) }

    private fun posiciones(p: CampaignEscortPolice) = p.activeUnits().associate { it.id to it.location }

    private fun tick(p: CampaignEscortPolice, now: Long) =
        p.tick(jugadorLat, jugadorLon, prankedyLat, prankedyLon, now = now)

    @Test
    fun alEmpezarLaEscoltaLosPoliciasGuardanLaDistanciaInicial() {
        val escolta = escoltaRecienCreada()
        val antes = posiciones(escolta)
        assertEquals(CampaignEscortPolice.COP_COUNT, antes.size)

        // Un segundo después de aparecer, Prankedy (~25 m) está dentro de la distancia que mantienen.
        tick(escolta, ahora + 1_000L)

        assertEquals(antes, posiciones(escolta), "Al empezar la escolta no deben acercarse a ~25 m")
        assertTrue(escolta.activeUnits().none { it.isMoving })
    }

    @Test
    fun aMitadDeLaRampaTodaviaGuardanLaDistancia() {
        val escolta = escoltaRecienCreada()
        val antes = posiciones(escolta)

        // A los 30 s la distancia que guardan (~27 m) aún es mayor que la de Prankedy (~25 m). Con el reloj
        // mezclado de antes la rampa ya estaba acabada y aquí se movían.
        tick(escolta, ahora + 30_000L)

        assertEquals(antes, posiciones(escolta), "A los 30 s de escolta aún no deben acercarse")
        assertTrue(escolta.activeUnits().none { it.isMoving })
    }

    @Test
    fun alAcabarLaRampaLosPoliciasSiSeAcercan() {
        val escolta = escoltaRecienCreada()
        val antes = posiciones(escolta)

        // Pasada la rampa entera, la distancia que guardan es la de contacto (~3 m): echan a andar. (Este test
        // no distingue el reloj mezclado de antes, que también acababa la rampa; vigila que la rampa termine.)
        tick(escolta, ahora + CampaignEscortPolice.CLOSE_IN_MS + 1_000L)

        assertFalse(antes == posiciones(escolta), "Pasada la rampa deben moverse hacia Prankedy")
    }
}
