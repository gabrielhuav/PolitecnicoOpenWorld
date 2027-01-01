package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Letrero3dTest {
    private val l = Letrero3d()

    @Test
    fun entre_calle_y_calle_conserva_el_nombre_solo_un_momento() {
        l.poner("Calle Uno", null, 0f, 0f, 0)
        l.poner(null, "Col. Centro", 10f, 0f, 2_900)
        assertEquals("Calle Uno", l.texto)
        l.poner(null, "Col. Centro", 10f, 0f, 3_100)
        assertEquals("Col. Centro", l.texto)
        // Ya dijo la colonia: no regresa a la calle de antes.
        l.poner(null, "Col. Centro", 10f, 0f, 3_200)
        assertEquals("Col. Centro", l.texto)
    }

    @Test
    fun no_arrastra_un_edificio_a_otra_parte() {
        l.poner("Edificio G", null, 0f, 0f, 0)
        l.poner(null, null, 400f, 0f, 100)
        assertEquals("", l.texto)
        l.poner("Edificio G", null, 0f, 0f, 200)
        l.poner(null, "Col. San Pablo Xalpa", 61f, 0f, 300)
        assertEquals("Col. San Pablo Xalpa", l.texto)
    }

    @Test
    fun avisa_solo_al_llegar_a_otro_lugar_con_nombre_propio() {
        assertFalse(l.poner("Calle Uno", null, 0f, 0f, 0))
        assertFalse(l.poner("Calle Uno", null, 5f, 0f, 300))
        assertFalse(l.poner(null, "Col. Centro", 100f, 0f, 600))
        assertFalse(l.poner("Calle Uno", null, 0f, 0f, 900))
        assertTrue(l.poner("Calle Dos", null, 50f, 0f, 1_200))
    }

    @Test
    fun la_colonia_es_la_mas_cercana_y_lejos_de_todas_no_inventa() {
        assertEquals("Col. Santa Catarina", Colonias3d.cerca(19.4918, -99.1755))
        assertEquals("U.P. Adolfo López Mateos", Colonias3d.cerca(19.5003, -99.1373))
        assertNull(Colonias3d.cerca(19.4326, -99.1332))
        assertNull(Colonias3d.cerca(0.0, 0.0))
    }

    @Test
    fun la_plaza_toma_el_nombre_de_su_calle_sin_el_tipo() {
        assertEquals("Plaza Manuel Acuña", Mundo3d.nombreDePlaza("Calle Manuel Acuña"))
        assertEquals("Plaza de las Culturas", Mundo3d.nombreDePlaza("Avenida de las Culturas"))
        assertEquals("Plaza Guayaquil", Mundo3d.nombreDePlaza("Guayaquil"))
    }
}
