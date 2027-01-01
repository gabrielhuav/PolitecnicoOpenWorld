package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** El lugar que oye el jugador en la ciudad de verdad, mirado al mismo ritmo que `Sonido3d`. */
class LugarSonido3dTest {
    private val mundo by lazy {
        val campus = CampusPuesto(PaqueteP3d.leer(File("src/main/assets/WORLD3D/uam_azc.p3d").readBytes())!!, 0f, 0f); val cab = campus.paquete.cabecera
        val calles = PaqueteCalles.leer(File("src/main/assets", PaqueteCalles.RUTA_UAM_AZC).readText())!!
        val proy = Proyeccion3d(cab.lat0, cab.lon0)
        val red = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, 0f, 0f, calles.datos)
        Mundo3d(proy, listOf(campus), CiudadPlan(red, calles.huellas(proy), listOf(campus.perimetro), campus.puertas)) { null }
    }
    private val m = MezclaSonido3d(Random(1))
    private val o = Oyente3d()
    private val lugar = LugarSonido3d()
    private var ahora = 1_000_000L
    private var vuelta = 0

    /** Cuántas veces rechina la reja en [n] décimas de segundo, moviéndose [dx] metros en cada una. */
    private fun rejas(n: Int, dx: Float = 0f): Int {
        var r = 0
        repeat(n) {
            o.x += dx; ahora += 100
            m.actualizar(o, lugar, emptyList(), ahora, 0.1f)
            for (i in 0 until m.sueltos.n) if (m.sueltos.sonido[i] == SonidoMundo3d.REJA_OXIDADA) r++
            if (vuelta++ % 9 == 0) lugar.mirar(mundo, o.x, o.z)
        }
        return r
    }

    @Test
    fun la_reja_rechina_al_entrar_caminando_y_no_al_aparecer_dentro() {
        val a = mundo.campus[0].paquete.cabecera.aparicion!!
        // El primer sonido corre antes que el primer dibujo: el jugador todavía no está en su lugar.
        o.x = a.x + 2_000f; o.z = a.z
        assertEquals(0, rejas(1))
        o.x = a.x
        assertEquals("al abrir el mundo", 0, rejas(30))
        assertEquals(TipoLugar.CAMPUS, lugar.tipo)
        assertFalse(lugar.aparecio)

        var pasos = 0
        while (mundo.enCampus(o.x, o.z) != null && pasos++ < 2_000) rejas(1, 0.6f)
        assertEquals("al salir", 0, rejas(20, 0.6f))
        assertTrue("sigue dentro", lugar.tipo != TipoLugar.CAMPUS)
        rejas(300)
        assertEquals("al volver caminando", 1, rejas(60, -0.6f))
        assertNotNull(mundo.enCampus(o.x, o.z))

        o.x += 1_500f; rejas(320)
        assertTrue(lugar.tipo != TipoLugar.CAMPUS)
        o.x = a.x
        assertEquals("al revivir o viajar", 0, rejas(30))
        assertEquals(TipoLugar.CAMPUS, lugar.tipo)
    }
}
