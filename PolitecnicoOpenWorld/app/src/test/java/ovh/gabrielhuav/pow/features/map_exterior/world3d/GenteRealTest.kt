package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.domain.models.survival.StreetFoodRules
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.io.File
import kotlin.math.abs

/** El reparto de gente con los paquetes y la ciudad de verdad. */
class GenteRealTest {
    private val carpeta = File("src/main/assets/WORLD3D")
    private fun paquete(n: String) = PaqueteP3d.leer(File(carpeta, "$n.p3d").readBytes())!!
    private val gente = paquete("gente").cabecera.modelos.map { it.n }.toSet()
    private val deSiempre = paquete("personajes").cabecera.modelos.map { it.n }.toSet()

    /** Un martes de juego: el día 1 de cada siete. */
    private val martes = (70_000L * 7 + 1) * DayRules.DAY_MS + 1000L
    private val sabado = martes + 4 * DayRules.DAY_MS
    private fun aLas(h: Int, dia: Long = martes) = dia + h * (DayRules.DAY_MS / 24)

    private val mundo by lazy {
        val campus = CampusPuesto(paquete("uam_azc"), 0f, 0f); val cab = campus.paquete.cabecera
        val calles = PaqueteCalles.leer(File("src/main/assets", PaqueteCalles.RUTA_UAM_AZC).readText())!!
        val proy = Proyeccion3d(cab.lat0, cab.lon0)
        val red = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, 0f, 0f, calles.datos)
        Mundo3d(proy, listOf(campus), CiudadPlan(red, calles.huellas(proy), listOf(campus.perimetro), campus.puertas)) { null }
    }
    private fun estado(x: Float, z: Float, hora: Int, vararg n: Npc) = WorldMapState(currentLocation = mundo.proy.geo(x, z), gameHour = hora, npcs = n.toList())
    private fun persona(id: String, x: Float, z: Float, tipo: NpcType = NpcType.PERSON) = Npc(id = id, type = tipo, location = mundo.proy.geo(x, z), speed = 0.0)
    private fun puestos() = (-10..10).flatMap { i -> (-10..10).flatMap { j -> mundo.plan.zona(i, j)?.objetos.orEmpty() } }
    private fun vecinos() = (-10..10).flatMap { i -> (-10..10).flatMap { j -> mundo.plan.zona(i, j)?.vecinos.orEmpty() } }
    private fun cerca(ax: Float, az: Float, bx: Float, bz: Float) = (ax - bx) * (ax - bx) + (az - bz) * (az - bz)
    private fun escena() = Escena3d().also { it.disponibles = gente + deSiempre }

    /** La Alameda Norte mide varias zonas de 64 m; estos son sus puntos a más de una zona de la que guarda su centro. */
    private fun orillasDelParque(): List<Pair<Float, Float>> {
        val p = mundo.plan.huellas.first { it.nombre == "Alameda Norte" && it.clase == ClaseHuella.PARQUE }.p
        val xs = p.filterIndexed { i, _ -> i % 2 == 0 }; val zs = p.filterIndexed { i, _ -> i % 2 == 1 }
        val ix = CiudadPlan.indice((xs.min() + xs.max()) / 2f); val iz = CiudadPlan.indice((zs.min() + zs.max()) / 2f)
        val l = ArrayList<Pair<Float, Float>>()
        var x = xs.min() + 4f
        while (x < xs.max()) {
            var z = zs.min() + 4f
            while (z < zs.max()) {
                val lejos = abs(CiudadPlan.indice(x) - ix) > 1 || abs(CiudadPlan.indice(z) - iz) > 1
                if (lejos && dentroPoligono(p, x, z) && mundo.enCampus(x, z) == null) l.add(x to z)
                z += 16f
            }
            x += 16f
        }
        return l
    }

    @Test
    fun los_81_modelos_tienen_lugar_y_todo_nombre_existe_en_un_paquete() {
        val usados = ReglasGente.TODOS.flatMap { r -> r.pesos.map { it.first } }.toSet()
        assertEquals(81, gente.size)
        assertEquals("sin lugar", emptySet<String>(), gente - usados)
        assertEquals("no existen", emptySet<String>(), usados - gente - deSiempre)
        assertTrue("los dos paquetes comparten nombres", (gente intersect deSiempre).isEmpty())
        assertTrue(gente.containsAll(ReglasGente.NINOS) && (gente + deSiempre).containsAll(ReglasGente.LLAMATIVOS))
    }

    @Test
    fun la_gente_conserva_su_modelo_aunque_camine_se_aleje_o_cambie_la_hora() {
        val e = escena(); val a = mundo.campus[0].paquete.cabecera.aparicion!!
        val ids = List(12) { "p$it" }
        fun cuadro(x: Float, hora: Int, n: Int = 1) { repeat(n) { e.actualizar(estado(a.x, a.z, hora, *ids.mapIndexed { i, id -> persona(id, x + i, a.z + 2f) }.toTypedArray()), mundo, 0.033f, aLas(hora), Calidad3d.MEDIA) } }
        fun visto() = e.actores.filter { it.id in ids }.associate { it.id to it.modelo }
        cuadro(a.x, 12); val antes = visto()
        assertEquals(12, antes.size)
        for ((id, m) in antes) assertEquals(ReglasGente.peaton(id, LugarGente.CAMPUS, Momento.DIA, false), m)
        // Más lejos de lo que se dibuja, de noche, y el tiempo suficiente para que se borre el actor y se revisen los trajes dos veces.
        cuadro(a.x + 2000f, 23, 1300); assertTrue(visto().isEmpty())
        cuadro(a.x + 60f, 23); assertEquals(antes, visto())
    }

    @Test
    fun sin_el_paquete_nuevo_todos_se_ven_como_antes_y_al_cargarlo_recuperan_el_suyo() {
        val e = escena(); e.disponibles = emptySet()
        val a = mundo.campus[0].paquete.cabecera.aparicion!!
        val n = List(10) { persona("q$it", a.x + it, a.z + 2f) }.toTypedArray() + persona("z", a.x, a.z + 4f, NpcType.ZOMBIE) + persona("c", a.x, a.z + 5f, NpcType.POLICE_COP)
        fun visto(): Map<String, String> { e.actualizar(estado(a.x, a.z, 12, *n), mundo, 0.033f, aLas(12), Calidad3d.ALTA); return e.actores.associate { it.id to it.modelo } }
        val sin = visto()
        for (i in 0..9) assertEquals(ReglasGente.deAntes("q$i", true), sin["q$i"])
        assertEquals("policia", sin["c"]); assertEquals(ReglasGente.zombiDeAntes("z"), sin["z"])
        e.disponibles = gente + deSiempre
        val con = visto()
        assertNotEquals(sin, con); assertEquals(ReglasGente.zombi("z"), con["z"]); assertEquals(ReglasGente.policia("c"), con["c"])
    }

    @Test
    fun en_todo_un_parque_grande_la_gente_es_de_plaza() {
        val orillas = orillasDelParque()
        assertTrue("solo ${orillas.size} puntos", orillas.size > 100)
        val ids = List(12) { "parque$it" }; val debe = ids.associateWith { ReglasGente.peaton(it, LugarGente.PLAZA, Momento.FIN_DIA, false) }
        for ((x, z) in orillas.filterIndexed { i, _ -> i % (orillas.size / 12) == 0 }) {
            val e = escena()
            e.actualizar(estado(x, z, 12, *ids.map { persona(it, x, z) }.toTypedArray()), mundo, 0.033f, aLas(12, sabado), Calidad3d.MEDIA)
            assertEquals("$x, $z", debe, e.actores.filter { it.id in ids }.associate { it.id to it.modelo })
        }
    }

    /** En línea el otro jugador llega como un peatón más, sin decir si pelea o huye. */
    @Test
    fun otro_jugador_nunca_es_un_nino() {
        val (x, z) = orillasDelParque().first()
        for (vez in 0..11) {
            val ids = List(40) { "Player_${vez * 40 + it}" }
            val e = escena()
            e.actualizar(estado(x, z, 12, *ids.map { persona(it, x, z).copy(isRemote = true, displayName = it) }.toTypedArray()), mundo, 0.033f, aLas(12, sabado), Calidad3d.ALTA)
            val visto = e.actores.filter { it.id in ids }
            assertEquals(40, visto.size)
            assertTrue(visto.none { it.modelo in ReglasGente.NINOS })
            for (a in visto) assertEquals(ReglasGente.peaton(a.id, LugarGente.PLAZA, Momento.FIN_DIA, true), a.modelo)
        }
    }

    @Test
    fun la_gente_de_la_escolta_se_ve_como_antes() {
        val (x, z) = orillasDelParque().first(); val e = escena()
        val n = List(20) { persona("CAMPAIGN_ROUTE_$it", x, z) } + persona("CAMPAIGN_COP_0", x, z, NpcType.POLICE_COP)
        e.actualizar(estado(x, z, 12, *n.toTypedArray()), mundo, 0.033f, aLas(12), Calidad3d.ALTA)
        val visto = e.actores.associate { it.id to it.modelo }
        for (i in 0..19) assertEquals(ReglasGente.deAntes("CAMPAIGN_ROUTE_$i", false), visto["CAMPAIGN_ROUTE_$i"])
        assertEquals(ReglasGente.POLICIA_DE_ANTES, visto["CAMPAIGN_COP_0"])
    }

    /** Altos y bajitos quedan sentados en la banca, no dentro, y sin meter los pies en el piso. */
    @Test
    fun sentados_quedan_a_la_altura_del_asiento() {
        val m = FloatArray(Animacion3d.MAX_HUESOS * 12); val baja = -0.36f
        val quienes = LugarGente.entries.flatMap { l -> Momento.entries.flatMap { ReglasGente.lista(l, it).adultos.pesos.map { p -> p.first } } }.toSet()
        for (p in listOf(paquete("gente"), paquete("personajes"))) for (n in quienes) {
            val g = p.modelo(n) ?: continue; val e = Esqueleto3d(g.huesos)
            Animacion3d.persona(m, e, Pose3d.SENTADO, 0f, 0f, 0f)
            fun alto(hueso: Int, x: Float, y: Float, z: Float) = m[hueso * 12 + 4] * x + m[hueso * 12 + 5] * y + m[hueso * 12 + 6] * z + m[hueso * 12 + 7] + baja
            assertEquals("cadera de $n", 0.52f, alto(0, e.p[0], e.p[1], e.p[2]), 0.01f)
            val pies = (0 until g.nVertices).filter { g.w[it].toInt() in 6..9 }.minOf { alto(g.w[it].toInt(), g.pos[it * 3], g.pos[it * 3 + 1], g.pos[it * 3 + 2]) }
            assertTrue("pies de $n a $pies", pies > -0.06f)
        }
    }

    @Test
    fun quien_se_vuelve_zombi_cambia_de_modelo() {
        val e = escena(); val a = mundo.campus[0].paquete.cabecera.aparicion!!
        fun con(t: NpcType): String { e.actualizar(estado(a.x, a.z, 12, persona("w", a.x, a.z + 2f, t)), mundo, 0.033f, aLas(12), Calidad3d.MEDIA); return e.actores.first { it.id == "w" }.modelo }
        assertFalse(con(NpcType.PERSON).startsWith("zombi")); assertTrue(con(NpcType.ZOMBIE).startsWith("zombi"))
    }

    @Test
    fun junto_a_cada_puesto_esta_su_vendedor_quieto_y_se_va_si_lo_tumban() {
        for (modelo in listOf("puesto_tacos", "puesto_tamales", "puesto_elotes", "organillo")) {
            val o = puestos().first { it.modelo == modelo }; val v = vecinos().first { it.pose == Pose3d.ATENDER && cerca(it.x, it.z, o.x, o.z) < 1.6f * 1.6f }
            val quienes = ReglasGente.VENDEDORES.getValue(modelo).pesos.map { it.first }
            val e = escena()
            fun cuadro() = e.actualizar(estado(o.x, o.z + 1.5f, 12), mundo, 0.033f, aLas(12), Calidad3d.BAJA)
            fun encargado() = e.actores.firstOrNull { it.x == v.x && it.z == v.z }
            cuadro(); val m = encargado()!!.modelo
            assertTrue("$modelo lo atiende $m", m in quienes)
            repeat(60) { cuadro() }
            assertEquals(m, encargado()!!.modelo)
            assertTrue("demasiados vecinos en gama baja", e.actores.size <= Calidad3d.BAJA.maxPersonas / 2)
            // No es un bulto: se puede seguir comprando donde se compraba.
            if (StreetFoodRules.menuOf(modelo).isNotEmpty()) assertEquals(o, ovh.gabrielhuav.pow.features.map_exterior.viewmodel.puestoDeComida(mundo.plan, o.x, o.z))
            o.tumbar(true)
            repeat(200) { cuadro() }
            assertTrue("$modelo tirado y sigue su gente", e.actores.none { a -> a.modelo in quienes && cerca(a.x, a.z, v.x, v.z) < 1f })
            o.tumbar(false)
        }
    }
}
