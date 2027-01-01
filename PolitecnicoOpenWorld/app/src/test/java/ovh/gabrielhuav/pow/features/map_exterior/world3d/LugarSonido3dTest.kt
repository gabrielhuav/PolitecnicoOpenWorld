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

    /** El primer objeto de la ciudad que cumple, mirado desde donde está. */
    private fun junto(modelo: String): Objeto3d {
        for (i in -20..20) for (j in -20..20) mundo.plan.zona(i, j)?.objetos?.firstOrNull { it.modelo == modelo }?.let { lugar.mirar(mundo, it.x, it.z); return it }
        error("no hay $modelo")
    }

    @Test
    fun dice_cual_puesto_esta_mas_cerca() {
        for ((modelo, suena) in listOf(
            "puesto_tacos" to SonidoMundo3d.PUESTO_TACOS_PLANCHA, "puesto_tacos_rojo" to SonidoMundo3d.PUESTO_TROMPO_PASTOR,
            "puesto_tamales" to SonidoMundo3d.PUESTO_TAMALES_VAPOR, "puesto_jugos" to SonidoMundo3d.PUESTO_JUGOS,
            "carrito_elotes" to SonidoMundo3d.PUESTO_ELOTES, "puesto_tianguis" to SonidoMundo3d.AMBIENTE_MERCADO,
        )) {
            junto(modelo)
            assertEquals(modelo, suena, lugar.puesto)
            assertEquals(modelo, 0f, lugar.comida, 0.01f)
            if (modelo.startsWith("puesto")) assertEquals(modelo, 0f, lugar.techo, 0.01f)
        }
        junto("carrito_paletas"); assertEquals(0f, lugar.paletas, 0.01f)
        junto("globero"); assertEquals(0f, lugar.globero, 0.01f)
        junto("organillo"); assertEquals(0f, lugar.organillo, 0.01f)
        val p = mundo.plan.plazas.first(); lugar.mirar(mundo, p[0], p[1]); assertTrue("${lugar.bafles}", lugar.bafles < 45f)
        val t = junto("puesto_tacos"); t.tumbar(true); lugar.mirar(mundo, t.x, t.z)
        assertTrue("el que se llevó un coche ya no fríe", lugar.comida > 0.5f)
    }

    @Test
    fun apunta_los_topes_y_las_coladeras_de_alrededor() {
        val t = junto("tope")
        assertTrue((0 until lugar.nTopes).any { lugar.topes[it * 2] == t.x && lugar.topes[it * 2 + 1] == t.z })
        assertEquals("encima de la calle se rueda en pavimento", Piso3d.CONCRETO, lugar.rodado)
        val c = (-20..20).firstNotNullOf { i -> (-20..20).firstNotNullOfOrNull { j -> mundo.plan.zona(i, j)?.pintas?.firstOrNull { it.celda == Celda.coladera } } }
        lugar.mirar(mundo, c.x, c.z)
        assertTrue((0 until lugar.nColaderas).any { lugar.coladeras[it * 2] == c.x && lugar.coladeras[it * 2 + 1] == c.z })
        // En ningún lugar de la ciudad se llenan las listas: no se pierde ninguno.
        var mas = 0
        for (i in -12..12) for (j in -12..12) { lugar.mirar(mundo, i * 64f, j * 64f); mas = maxOf(mas, lugar.nTopes, lugar.nColaderas) }
        assertTrue("$mas", mas in 1 until lugar.topes.size / 2)
    }

    /** Lejos de las calles suena el terreno que se dibuja ahí (`CiudadPlan.terreno`): patio junto a las casas; más allá, tierra o pasto. */
    @Test
    fun los_baldios_no_son_todos_de_lo_mismo() {
        val vistos = HashSet<Piso3d>()
        for (i in -40..40) for (j in -40..40) {
            val x = i * 13f; val z = j * 13f
            if (mundo.enCampus(x, z) != null || mundo.plan.rejilla.borde(x, z) < 4f) continue
            lugar.mirar(mundo, x, z); if (lugar.tipo != TipoLugar.VERDE) vistos += lugar.piso
        }
        assertEquals(setOf(Piso3d.CONCRETO, Piso3d.TIERRA, Piso3d.PASTO), vistos - Piso3d.LOSETA)
        val atras = mundo.plan.todosLosLotes().filter { it.conPerro || it.uso == UsoLote.NEGOCIO }.map { l ->
            lugar.mirar(mundo, l.cx - l.nx * (l.fondo + 0.5f), l.cz - l.nz * (l.fondo + 0.5f)); lugar.piso
        }
        assertTrue("${atras.groupingBy { it }.eachCount()}", atras.count { it == Piso3d.CONCRETO } > atras.size * 9 / 10)
    }

    /** Recorre de ida y vuelta las calles largas de la ciudad por su carril, a [v] m/s, y cuenta lo suelto que se oye por minuto. */
    private fun paseo(v: Float, minutos: Int): Map<String, Float> {
        val calles = mundo.plan.calles.filter { it.autos && it.total > 150f }
        val q = FloatArray(4); val s = HashMap<String, Int>()
        var vueltas = 0; var ci = 0; var hecho = 0f
        while (vueltas < minutos * 600) {
            val c = calles[ci % calles.size]
            hecho += v * 0.1f
            if (hecho > c.total - 1f) { ci += 7; hecho = 0f; continue }
            c.en(hecho, q)
            o.x = q[0] - q[3] * 1.5f; o.z = q[1] + q[2] * 1.5f; o.orilla = mundo.plan.rejilla.borde(o.x, o.z)
            if (vueltas++ % 9 == 0) lugar.mirar(mundo, o.x, o.z)
            ahora += 100; m.actualizar(o, lugar, emptyList(), ahora, 0.1f)
            for (i in 0 until m.sueltos.n) s.merge(m.sueltos.sonido[i].familia, 1, Int::plus)
        }
        return s.mapValues { it.value / minutos.toFloat() }
    }

    @Test
    fun por_la_ciudad_de_verdad_no_es_un_relajo() {
        o.hora = 12; o.aPie = 2f
        val aPie = paseo(2f, 15).filterKeys { !it.startsWith("PASO") }
        assertTrue("$aPie", aPie.values.sum() in 1f..6f)
        m.silencio(); o.aPie = 0f; o.conduciendo = true; o.velocidad = 14f
        val coche = paseo(14f, 15)
        assertTrue("$coche", coche.getValue("TOPE") in 0.3f..4f && coche.getValue("BACHE") in 0.3f..6f)
        assertTrue("$coche", coche.values.sum() in 2f..12f)
    }

    @Test
    fun las_casas_con_letrero_tienen_perro() {
        // El letrero se escoge al armar la casa: antes de dibujarla nadie sabe que hay perro.
        lugar.mirar(mundo, 200f, 0f); assertEquals(LugarSonido3d.LEJOS, lugar.perro, 0f)
        for (i in -5..5) for (j in -5..5) mundo.zonaCiudad(i, j)
        val con = mundo.plan.todosLosLotes().filter { it.conPerro }
        assertTrue("${con.size}", con.size in 3..400)
        val l = con.first(); lugar.mirar(mundo, l.cx + 3f, l.cz)
        assertTrue("${lugar.perro}", lugar.perro <= 3.01f)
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
