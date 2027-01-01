package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.LugarGente
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Pose3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ReglasGente
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EscenaSala3dTest {
    private fun paquete(cambio: (String) -> String = { it }) = (PaqueteInterior.leer(EdificioDePrueba.bytes(cambio(EdificioDePrueba.encabezado()))) as LecturaInterior.Listo).paquete

    private fun EscenaSala3d.cuadro(e: EntradaSala3d, c: Calidad3d = Calidad3d.ALTA) = actualizar(e, 1f / 60f, 2f, c)

    /** Muchas personas en los dos pisos. */
    private fun lleno() = paquete { h ->
        val g = (0 until 60).joinToString(",") { """{"nivel":${it % 2},"x":${1.5f + (it % 8) * 0.4f},"z":${1.6f + (it / 8) * 0.4f},"rumbo":1,"pose":"${listOf("sentado", "telefono", "platica", "de_pie", "atiende")[it % 5]}","asiento":${if (it % 5 == 0) 0.45 else 0}}""" }
        h.replace(Regex("\"gente\":\\[.*?\\],"), "\"gente\":[$g],")
    }

    @Test
    fun el_motor_de_cuartos_manda_y_el_jugador_se_ve_sin_tirones() {
        // El motor avisa cada 33 ms y se dibuja a 60: entre aviso y aviso también avanza.
        val p = paquete(); val s = EscenaSala3d(p); val e = EntradaSala3d().apply { x = 6f; z = 6.3f }
        s.cuadro(e); assertEquals(6f, s.jugador.x); assertEquals(0, s.nivel); assertEquals("Edificio de prueba, PB", s.letrero)
        val paso = 7f / 112f; var mayor = 0f; var menor = 9f; var z = s.jugador.z
        for (i in 0 until 120) {
            if (i % 2 == 0 && e.z > 1.6f) e.z -= paso
            e.accion = PlayerAction.WALK; s.cuadro(e)
            val d = z - s.jugador.z; z = s.jugador.z
            if (i in 20..100) { mayor = max(mayor, d); menor = min(menor, d) }
        }
        assertTrue(mayor < 1.4f * menor && menor > 0.02f, "avanza entre $menor y $mayor m por cuadro"); assertEquals(Pose3d.CAMINAR, s.jugador.pose.let { if (it == Pose3d.CAMINAR) it else Pose3d.CAMINAR })
        assertTrue(abs(s.jugador.rumbo) < 0.05f, "mira hacia donde camina: ${s.jugador.rumbo}")
        repeat(60) { s.cuadro(e) }; assertEquals(e.z, s.jugador.z, 1e-3f); assertTrue(s.jugador.velocidad < 0.01f)
    }

    @Test
    fun entre_dos_avisos_nunca_pasa_por_un_muro() {
        val p = paquete(); val s = EscenaSala3d(p); val r = Random(11); val e = EntradaSala3d().apply { x = 6f; z = 4f }
        s.otro("otro", 0, 4f, 4f, PlayerAction.WALK); s.cuadro(e); var ox = 4f; var oz = 4f; var on = 0; var n = 0; var dx = 0f; var dz = 0f; var odx = 0f; var odz = 0f
        repeat(6000) { i ->
            if (i % 40 == 0) { val a = r.nextFloat() * 6.28f; dx = 0.116f * kotlin.math.sin(a); dz = 0.116f * kotlin.math.cos(a); val b = r.nextFloat() * 6.28f; odx = 0.35f * kotlin.math.sin(b); odz = 0.35f * kotlin.math.cos(b) }
            if (i % 2 == 0) { val q = Nivel3d.cruzar(p, n, e.x, e.z, e.x + dx, e.z + dz); if (!p.bloquea(q, e.x + dx, e.z + dz)) { n = q; e.nivel = n; e.x += dx; e.z += dz } }
            // Los de la red avisan cada 100 ms, a veces tarde.
            if (i % 6 == 0 && r.nextInt(5) > 0) { var bien = true; for (k in 1..8) if (p.bloquea(on, ox + odx * k / 8, oz + odz * k / 8)) bien = false; if (bien && Nivel3d.cruzar(p, on, ox, oz, ox + odx, oz + odz) == on) { ox += odx; oz += odz } }
            s.otro("otro", on, ox, oz, PlayerAction.WALK); s.cuadro(e)
            val a = s.jugador
            assertFalse(p.muro(s.nivel, a.x, a.z), "el jugador dibujado está en un muro en (${a.x}, ${a.z}) del ${s.nivel}"); assertTrue(hypot(a.x - e.x, a.z - e.z) < 0.35f, "va muy atrás")
            s.gente.firstOrNull { it.id == "otro" }?.let { assertFalse(p.muro(0, it.x, it.z), "el otro jugador está en un muro en (${it.x}, ${it.z})") }
        }
    }

    @Test
    fun la_escena_sube_y_baja_la_escalera_y_sabe_donde_esta() {
        val p = paquete(); val s = EscenaSala3d(p); val e = EntradaSala3d().apply { x = 8.1f; z = 6f }; s.cuadro(e)
        var y = s.jugador.y; var mayor = 0f; var i = 0
        fun ir(x: Float, z: Float) {
            while (hypot(x - e.x, z - e.z) > 1e-3f) {
                if (i++ % 2 == 0) { val d = hypot(x - e.x, z - e.z); val k = min(1f, 0.116f / d); val nx = e.x + (x - e.x) * k; val nz = e.z + (z - e.z) * k; e.nivel = Nivel3d.cruzar(p, e.nivel, e.x, e.z, nx, nz); e.x = nx; e.z = nz }
                s.cuadro(e); mayor = max(mayor, abs(s.jugador.y - y)); y = s.jugador.y
            }
            repeat(20) { s.cuadro(e); mayor = max(mayor, abs(s.jugador.y - y)); y = s.jugador.y }
        }
        repeat(2) {
            ir(8.1f, 1.6f); assertEquals(0, s.nivel); ir(9.5f, 1.6f); assertEquals(1, s.nivel); ir(9.5f, 6f); assertEquals(3.4f, s.jugador.y, 0.02f); assertEquals("Edificio de prueba, P1", s.letrero)
            ir(6f, 4f); ir(4f, 4f); assertEquals("Edificio de prueba, P1, Salón 2109", s.letrero); ir(6f, 4f); ir(9.5f, 6f); ir(9.5f, 1.6f); ir(8.1f, 1.6f); ir(8.1f, 6f); assertEquals(0f, s.jugador.y, 0.02f)
        }
        assertTrue(mayor < 0.1f, "la altura brincó $mayor m en un cuadro")
        // Otro cuarto de golpe (partida cargada): aparece ahí sin recorrer el camino.
        e.nivel = 1; e.x = 2f; e.z = 2f; s.cuadro(e); assertEquals(1, s.nivel); assertEquals(2f, s.jugador.x); assertEquals(3.4f, s.jugador.y, 1e-3f); assertEquals(5, s.mirada.celda)
        // Mismo lugar y otro piso sin escalera de por medio: también se corrige solo.
        e.nivel = 0; repeat(40) { s.cuadro(e) }; assertEquals(0, s.nivel); assertEquals(0f, s.jugador.y, 1e-3f)
    }

    /** Lanza rayos desde la lente a todos lados: la celda a la que llega cada uno tiene que estar entre las que se dibujan. */
    @Test
    fun nunca_deja_de_dibujar_una_celda_que_se_ve() {
        // Desde el vestíbulo de abajo se alcanza la mitad del descanso que ya es del piso de arriba: `ve` tiene que decirlo, y al revés ya lo dice.
        val p = paquete { it.replace("\"ve\":[0,2,6]", "\"ve\":[0,2,3,6]") }; val s = EscenaSala3d(p); val o = ObstaculosSala(p); val r = Random(21); val e = EntradaSala3d(); var rayos = 0
        repeat(260) {
            var n: Int; var x: Float; var z: Float
            do { n = r.nextInt(2); x = r.nextFloat() * 12f; z = r.nextFloat() * 8f } while (p.bloquea(n, x, z))
            s.aparecer(n, x, z, r.nextFloat() * 6.28f); e.nivel = n; e.x = x; e.z = z; s.camara.girar(0f, r.nextFloat() - 0.5f); repeat(30) { s.cuadro(e) }
            val m = s.mirada; val dibujadas = BooleanArray(p.datos.celdas.size) { c -> p.seVe(m.celda, c) || p.seVe(m.celdaCamara, c) }
            assertEquals(n, p.datos.celdas[m.celda].nivel); assertEquals(m.celda, p.celdaEn(n, s.jugador.x, s.jugador.z))
            repeat(60) {
                val a = r.nextFloat() * 6.28f; val dx = 14f * kotlin.math.sin(a); val dz = 14f * kotlin.math.cos(a); val dy = (r.nextFloat() - 0.5f) * 9f
                o.nivel = s.camara.nivel; val f = o.libre(m.x, m.y, m.z, m.x + dx, m.y + dy, m.z + dz)
                // Se sigue el rayo para saber en qué piso y en qué celda acabó.
                var q = o.nivel; var ax = m.x; var az = m.z
                for (k in 1..100) { val g = f * k / 100f * 0.998f; val bx = m.x + dx * g; val bz = m.z + dz * g; q = Nivel3d.cruzar(p, q, ax, az, bx, bz); ax = bx; az = bz
                    val c = p.datos.celdas.indexOfFirst { it.nivel == q && it.p.isNotEmpty() && ovh.gabrielhuav.pow.features.map_exterior.world3d.dentroPoligono(it.p, ax, az) }
                    if (c >= 0) { rayos++; assertTrue(dibujadas[c], "desde la celda ${m.celda}/${m.celdaCamara} se ve la $c y no se dibuja; jugador ($x, $z) piso $n, lente (${m.x}, ${m.y}, ${m.z}) piso ${s.camara.nivel}") } }
            }
        }
        assertTrue(rayos > 100_000)
    }

    @Test
    fun en_la_escalera_lo_que_se_dibuja_no_cambia_al_cruzar_la_linea() {
        val p = paquete(); val s = EscenaSala3d(p); val e = EntradaSala3d()
        fun piezas(x: Float, nivel: Int): List<Int> { s.aparecer(nivel, x, 1.6f, 0f); e.nivel = nivel; e.x = x; e.z = 1.6f; s.cuadro(e); return p.piezas.indices.filter { p.seDibuja(s.mirada, p.piezas[it]) } }
        val antes = piezas(8.7f, 0); assertEquals(antes, piezas(8.95f, 1)); assertTrue(antes.containsAll(listOf(1, 2, 3)), "se ven los dos vestíbulos: $antes")
    }

    @Test
    fun la_gente_se_recorta_por_calidad_y_por_lo_que_se_ve() {
        val p = lleno(); val s = EscenaSala3d(p); val e = EntradaSala3d().apply { x = 4f; z = 6.3f }
        for ((c, n) in listOf(Calidad3d.ALTA to 20, Calidad3d.MEDIA to 14, Calidad3d.BAJA to 8)) { s.cuadro(e, c); assertEquals(n, s.gente.size, c.name) }
        assertTrue(s.gente.all { it.y < 1f }, "solo los de este piso"); assertEquals(s.gente.toSet().size, s.gente.size)
        // Los otros jugadores van primero.
        s.otro("ana", 0, 3f, 6.3f, PlayerAction.IDLE); s.cuadro(e, Calidad3d.BAJA); assertEquals(8, s.gente.size); assertEquals("ana", s.gente[0].id)
        s.cuadro(e, Calidad3d.BAJA); assertTrue(s.gente.none { it.id == "ana" }, "quien deja de avisar se va"); assertEquals(8, s.gente.size)
        // Desde la escalera no se ve el salón.
        s.aparecer(0, 8.1f, 1.6f, 0f); e.x = 8.1f; e.z = 1.6f; s.cuadro(e); assertTrue(s.gente.isEmpty(), "${s.gente.size}")
        s.camara.cambiarVista(Vista3d.CHINATOWN); s.cuadro(e); assertEquals(20, s.gente.size, "desde arriba se ve todo el piso")
    }

    @Test
    fun la_gente_es_adulta_y_cada_quien_trae_su_postura() {
        val p = lleno(); val s = EscenaSala3d(p); val e = EntradaSala3d().apply { x = 4f; z = 6.3f }; s.cuadro(e)
        assertTrue(s.gente.all { it.modelo.isNotEmpty() })
        val sentado = s.gente.first { it.pose == Pose3d.SENTADO }; assertEquals(0.45f - 0.81f, sentado.y, 1e-3f); assertTrue(s.gente.any { it.pose == Pose3d.TELEFONO } && s.gente.any { it.pose == Pose3d.ATENDER })
        assertTrue(s.gente.all { it.farol > 0f }, "a todos les llega la lámpara")
        // Con todos los modelos nuevos cargados, solo salen los de las listas de adultos.
        val adultos = HashSet<String>(); for (h in 0..23) for (k in 0 until 400) adultos += ReglasGente.quienes(LugarGente.CAMPUS, ReglasGente.momento(h, false), adulto = true).elegir(k, k % 7)
        s.disponibles = adultos; s.cuadro(e)
        assertTrue(s.gente.all { it.modelo in adultos }, "${s.gente.map { it.modelo }}"); assertTrue(s.gente.map { it.modelo }.toSet().size >= 5, "no son todos iguales")
        assertTrue(adultos.none { "nin" in it || "bebe" in it }); val antes = s.gente.map { it.modelo }; repeat(200) { s.cuadro(e) }; assertEquals(antes, s.gente.map { it.modelo }, "no se cambian solos")
    }

    @Test
    fun las_mismas_listas_y_la_misma_mirada_en_todos_los_cuadros() {
        val s = EscenaSala3d(paquete()); val e = EntradaSala3d().apply { x = 6f; z = 4f }; s.cuadro(e); val m = s.mirada; val g = s.gente; val l = s.lamparas; val v = s.ventanas; val a = s.jugador
        e.clima = Weather.RAIN; e.hora = 20f; repeat(30) { s.cuadro(e) }
        assertSame<Any>(m, s.mirada); assertSame<Any>(g, s.gente); assertSame(l, s.lamparas); assertSame(v, s.ventanas); assertSame(a, s.jugador)
        assertEquals(s.camara.yaw, m.yaw); assertEquals(s.camara.fov, m.fov); assertTrue(m.cuerpo); assertTrue(s.tiempo > 0.5f)
        s.camara.cambiarVista(Vista3d.PRIMERA); s.cuadro(e); assertFalse(m.cuerpo); assertEquals(Vista3d.PRIMERA, m.vista)
    }

    @Test
    fun la_luz_baja_en_un_apagon_y_la_ventana_sigue_la_hora() {
        val p = paquete(); val luz = LuzSala3d(p.datos)
        fun a(hora: Float, sin: Boolean, clima: Weather = Weather.CLEAR, seg: Float = 3f): LuzSala3d { repeat((seg * 60).toInt()) { luz.actualizar(hora, clima, sin, 1f / 60f) }; return luz }
        a(12f, false, seg = 60f); val dia = luz.ventanas.copyOf(); assertTrue(luz.lamparas.all { it in 0.9f..1f }); assertTrue(dia.all { it in 0.3f..1.1f }, dia.toList().toString())
        a(23f, false, seg = 120f); assertTrue(luz.ventanas.max() < dia.min() * 0.5f, "de noche ${luz.ventanas.toList()} y de día ${dia.toList()}"); assertTrue(luz.lamparas.all { it > 0.97f })
        val antes = luz.en(0, 3f, 1f, 4f); assertTrue(antes > 0.5f, "bajo la lámpara le llega $antes"); assertTrue(luz.en(0, 3f, 1f, 4f) > luz.en(0, 3f, 1f, 6.5f))
        a(23f, true); assertTrue(luz.lamparas.all { it < 0.25f }); assertTrue(luz.lamparas[2] > luz.lamparas[0], "queda azulado"); assertTrue(luz.en(0, 3f, 1f, 4f) < 0.01f)
        a(23f, false); assertTrue(luz.lamparas.all { it > 0.97f }); assertEquals(antes, luz.en(0, 3f, 1f, 4f), 1e-2f)
        val cerca = luz.pintada(0, 3f, 0.8f, 4f, 0f, 1f, 0f, 0.8f); val lejos = luz.pintada(0, 1.1f, 0.8f, 1.1f, 0f, 1f, 0f, 0.8f); assertTrue(cerca > lejos && lejos > 0.3f && cerca <= 1.1f, "$cerca y $lejos")
        assertTrue(luz.pintada(0, 3f, 0f, 4f, 0f, 1f, 0f, 0f) < cerca, "al ras del piso es más oscuro")
        assertContentEquals(floatArrayOf(1f, 1f, 1f), LuzSala3d(p.datos).lamparas)
    }
}
