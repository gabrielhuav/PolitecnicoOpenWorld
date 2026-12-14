package ovh.gabrielhuav.pow.domain.models.ai

import kotlin.test.Test
import kotlin.test.assertEquals

/** Regresión del tope de peatones del campus: evita que crezcan sin límite y frenen el mapa. */
class CampusPedestrianCapTest {

    @Test
    fun conDensidadNormalElTopeEsElBase() {
        assertEquals(36, campusPedestrianCap(1.0f))
    }

    @Test
    fun elTopeNuncaBajaDelMinimoNiPasaDelMaximo() {
        assertEquals(8, campusPedestrianCap(0.1f))
        assertEquals(100, campusPedestrianCap(5.0f))
    }

    @Test
    fun soloSeAgreganLosPeatonesQueCabenBajoElTope() {
        assertEquals(5, campusPedestriansToSpawn(alive = 30, cap = 36, requested = 5))
        assertEquals(1, campusPedestriansToSpawn(alive = 35, cap = 36, requested = 5))
    }

    @Test
    fun conElTopeLlenoOExcedidoNoSeAgregaNinguno() {
        assertEquals(0, campusPedestriansToSpawn(alive = 36, cap = 36, requested = 3))
        assertEquals(0, campusPedestriansToSpawn(alive = 40, cap = 36, requested = 3))
    }

    @Test
    fun unaSolicitudNegativaNoAgregaNinguno() {
        assertEquals(0, campusPedestriansToSpawn(alive = 0, cap = 36, requested = -2))
    }
}
