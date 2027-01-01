package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Cielos3dTest {
    private val dia = 48 * 60_000L

    @Test
    fun la_noche_es_una_sola_hasta_la_manana() {
        // Sesión que empezó a las 8 en un instante cualquiera.
        val origen = 1_790_000_123_456L
        fun diaA(horas: Double) = Cielos3d.dia(origen + (horas / 24 * dia).toLong(), (8 + horas) % 24, dia)
        assertEquals(diaA(0.1), diaA(23.9), "el día cambió antes de las 8")
        assertEquals(diaA(15.9), diaA(16.1), "el cielo brinca a medianoche")
        assertEquals(diaA(0.1) + 1, diaA(24.1))
    }

    @Test
    fun el_cielo_cambia_poco_a_poco_todo_el_dia() {
        val e = Cielos3d.Eleccion()
        for (d in 0L..1L) {
            var antes = mapOf<String, Float>()
            for (m in 0..1439) {
                Cielos3d.elegir(m / 60f, d, Weather.CLEAR, e)
                val ahora = if (e.a == e.b) mapOf(e.a to 1f) else mapOf(e.a to 1 - e.mezcla, e.b to e.mezcla)
                if (antes.isNotEmpty()) for (n in antes.keys + ahora.keys) assertTrue(abs((antes[n] ?: 0f) - (ahora[n] ?: 0f)) < 0.05f, "$n brinca a las ${m / 60f}")
                antes = ahora
            }
        }
    }

    /** Al apagar la supervivencia su último clima se queda en el estado: el mundo 3D no debe seguir bajo la lluvia. */
    @Test
    fun sin_supervivencia_el_cielo_esta_despejado() {
        val lloviendo = WorldMapState(survivalMode = true, survivalWeather = Weather.RAIN)
        assertEquals(Weather.RAIN, Cielos3d.clima(lloviendo))
        assertEquals(Weather.CLEAR, Cielos3d.clima(lloviendo.copy(survivalMode = false)))
    }

    /** Nunca hay más de dos texturas y fuera de los cambios hay una sola. */
    @Test
    fun el_relevo_guarda_dos_cielos_cuando_mucho_y_los_suelta() {
        val pedidos = ArrayList<String>(); val lugares = arrayOf("", "")
        var soltadas = 0
        val r = RelevoCielos({ pedidos.add(it) }) { lugares[it] = ""; soltadas++ }
        val e = Cielos3d.Eleccion()
        var conUno = 0; var conDos = 0; var antes = 0f; var puesto = ""
        var t = 8f
        while (t < 34.5f) {
            Cielos3d.elegir(t % 24f, 0, Weather.CLEAR, e)
            r.actualizar(e, 0.1f)
            if (pedidos.isNotEmpty()) { val n = pedidos.removeAt(0); val i = r.llego(n); if (i >= 0) { assertEquals("", lugares[i], "se encimó una textura"); lugares[i] = n } }
            if (r.abajo.isNotEmpty()) {
                assertEquals(r.abajo, lugares[r.lugarAbajo])
                if (r.arriba.isNotEmpty()) { conDos++; assertEquals(r.arriba, lugares[1 - r.lugarAbajo]) } else conUno++
                if (puesto == r.abajo) assertTrue(abs(antes - r.mezcla) < 0.06f, "brinco a las $t")
                antes = r.mezcla; puesto = r.abajo
            }
            t += 0.1f * 24f / (48 * 60)
        }
        assertEquals("manana", r.abajo.ifEmpty { "nada" })
        assertTrue(conDos < conUno, "$conDos cuadros con dos cielos y $conUno con uno")
        assertTrue(soltadas >= 7, "solo soltó $soltadas")
    }

    @Test
    fun si_llueve_de_golpe_cambia_sin_brincar_y_un_cielo_tardio_no_estorba() {
        val pedidos = ArrayList<String>(); val r = RelevoCielos({ pedidos.add(it) }) { }
        val e = Cielos3d.Eleccion()
        Cielos3d.elegir(13f, 0, Weather.CLEAR, e); r.actualizar(e, 0.1f); r.llego("mediodia")
        Cielos3d.elegir(13f, 0, Weather.RAIN, e); r.actualizar(e, 0.1f)
        assertEquals(listOf("mediodia", "tormenta"), pedidos)
        assertEquals(-1, r.llego("otro"))
        r.llego("tormenta")
        repeat(20) { r.actualizar(e, 0.1f) }
        assertTrue(r.mezcla in 0.3f..0.5f)
        repeat(60) { r.actualizar(e, 0.1f) }
        assertEquals("tormenta", r.abajo); assertEquals("", r.arriba)
        r.reiniciar(); r.actualizar(e, 0.1f)
        assertEquals("tormenta", pedidos.last())
        assertEquals(3, pedidos.size)
    }

    /** Al bajar la calidad, los cielos que ya están en la tarjeta se leen más chicos y entran en su mismo lugar, sin parpadear. */
    @Test
    fun al_cambiar_la_medida_se_reemplaza_el_cielo_que_se_ve() {
        val pedidos = ArrayList<String>(); val soltados = ArrayList<Int>(); val r = RelevoCielos({ pedidos.add(it) }, { soltados.add(it) })
        val e = Cielos3d.Eleccion().apply { a = "mediodia"; b = "tarde"; mezcla = 0f }
        r.releer(); r.actualizar(e, 0.1f)
        assertEquals(0, r.llego("mediodia"))
        r.actualizar(e, 0.1f)
        assertEquals(listOf("mediodia"), pedidos, "lo pidió dos veces sin motivo")
        r.releer(); r.actualizar(e, 0.1f); r.actualizar(e, 0.1f)
        assertEquals(listOf("mediodia", "mediodia"), pedidos)
        assertEquals("mediodia", r.abajo, "dejó de verse mientras llega el nuevo")
        assertEquals(0, r.llego("mediodia")); assertEquals(-1, r.llego("mediodia"))

        // A media mezcla hay dos, y uno que venía en camino con la medida de antes ya no sirve.
        e.mezcla = 0.5f; r.actualizar(e, 0.1f)
        r.releer(); assertEquals(-1, r.llego("tarde"))
        pedidos.clear(); r.actualizar(e, 0.1f)
        assertEquals(listOf("tarde"), pedidos, "primero lo que falta")
        assertEquals(1, r.llego("tarde")); r.actualizar(e, 0.1f)
        assertEquals(listOf("tarde", "mediodia"), pedidos)
        assertEquals(0, r.llego("mediodia")); repeat(5) { r.actualizar(e, 0.1f) }
        r.releer(); pedidos.clear(); r.actualizar(e, 0.1f); assertEquals(0, r.llego("mediodia")); r.actualizar(e, 0.1f); assertEquals(1, r.llego("tarde"))
        assertEquals(listOf("mediodia", "tarde"), pedidos)
        assertTrue(soltados.isEmpty(), "soltó un cielo que se estaba viendo")
    }

    /** Si el que sigue termina de entrar antes de leerse otra vez el de abajo, ese ya no se lee. */
    @Test
    fun un_cielo_que_ya_se_fue_no_se_vuelve_a_leer() {
        val pedidos = ArrayList<String>(); val r = RelevoCielos({ pedidos.add(it) }) { }
        val e = Cielos3d.Eleccion().apply { a = "mediodia"; b = "tarde"; mezcla = 1f }
        r.actualizar(e.apply { mezcla = 0f }, 0.1f); r.llego("mediodia"); r.actualizar(e.apply { mezcla = 1f }, 0.1f); r.llego("tarde")
        r.releer(); r.actualizar(e, 0.1f); pedidos.clear()
        repeat(60) { r.actualizar(e, 0.1f) }
        assertEquals("tarde", r.abajo); assertEquals("", r.arriba)
        assertEquals(-1, r.llego("mediodia"))
        r.actualizar(e, 0.1f)
        assertEquals(listOf("tarde"), pedidos)
        assertEquals(r.lugarAbajo, r.llego("tarde"))
    }
}
