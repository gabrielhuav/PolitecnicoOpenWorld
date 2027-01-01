package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Los vecinos que recorren su banqueta, en la ciudad de verdad alrededor de la UAM. */
class CaminantesRealTest {
    private val carpeta = File("src/main/assets/WORLD3D")
    private fun paquete(n: String) = PaqueteP3d.leer(File(carpeta, "$n.p3d").readBytes())!!
    private val modelos by lazy { (paquete("gente").cabecera.modelos + paquete("personajes").cabecera.modelos).map { it.n }.toSet() }
    private val mundo by lazy {
        val campus = CampusPuesto(paquete("uam_azc"), 0f, 0f); val cab = campus.paquete.cabecera
        val calles = PaqueteCalles.leer(File("src/main/assets", PaqueteCalles.RUTA_UAM_AZC).readText())!!
        val proy = Proyeccion3d(cab.lat0, cab.lon0)
        val red = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, 0f, 0f, calles.datos)
        Mundo3d(proy, listOf(campus), CiudadPlan(red, calles.huellas(proy), listOf(campus.perimetro), campus.puertas)) { null }
    }
    private val dia = (70_000L * 7 + 1) * DayRules.DAY_MS + 1000L
    private fun estado(x: Float, z: Float, hora: Int) = WorldMapState(currentLocation = mundo.proy.geo(x, z), gameHour = hora)
    private fun Escena3d.cuadro(x: Float, z: Float, hora: Int, c: Calidad3d, dt: Float = 1f / 30f) = actualizar(estado(x, z, hora), mundo, dt, dia + hora * (DayRules.DAY_MS / 24), c)
    private fun escena() = Escena3d().also { it.disponibles = modelos }

    /** Puntos sobre la banqueta de calles y avenidas a menos de medio kilómetro de la UAM. */
    private fun esquinas(tipo: TipoCalle, cada: Int): List<FloatArray> {
        val q = FloatArray(4)
        return mundo.plan.calles.filter { it.tipo == tipo && it.total > 40f }.map { it.en(it.total / 2f, q); floatArrayOf(q[0], q[1]) }
            .filter { hypot(it[0], it[1]) < 700f && mundo.enCampus(it[0], it[1]) == null }.filterIndexed { i, _ -> i % cada == 0 }
    }

    @Test
    fun hay_gente_en_las_calles_de_dia_y_casi_nadie_de_madrugada() {
        for (tipo in listOf(TipoCalle.AVENIDA, TipoCalle.CALLE)) {
            val puntos = esquinas(tipo, if (tipo == TipoCalle.AVENIDA) 1 else 6); assertTrue("solo ${puntos.size} puntos de $tipo", puntos.size > 8)
            var cerca = 0
            fun promedio(hora: Int): Float { var n = 0; for (p in puntos) { val e = escena(); repeat(12) { e.cuadro(p[0], p[1], hora, Calidad3d.ALTA) }; n += e.paseantes; cerca += e.actores.count { it.pose == Pose3d.CAMINAR && hypot(it.x - p[0], it.z - p[1]) < 45f } }; return n / puntos.size.toFloat() }
            val a = promedio(13); val juntos = cerca / puntos.size; val b = promedio(22); val c = promedio(3)
            println("$tipo, ${puntos.size} puntos: caminan $a de día, $b de noche y $c de madrugada; $juntos andan a menos de 45 m")
            assertTrue("$tipo vacía: $a", a >= if (tipo == TipoCalle.AVENIDA) 8f else 5f)
            assertTrue(b < a * 0.85f && c < b)
        }
    }

    @Test
    fun nadie_atraviesa_paredes_ni_camina_por_el_arroyo_de_otra_calle_y_no_hay_ninos() {
        var vistos = 0; var encimados = 0; var enBulto = 0
        for (p in esquinas(TipoCalle.AVENIDA, 5) + esquinas(TipoCalle.CALLE, 50)) {
            val e = escena(); val antes = HashMap<Actor3d, FloatArray>()
            repeat(900) { i ->
                e.cuadro(p[0], p[1], 13, Calidad3d.ALTA)
                for (a in e.actores) {
                    val q = antes[a]; antes[a] = floatArrayOf(a.x, a.z); if (q == null || a.pose != Pose3d.CAMINAR) continue
                    vistos++
                    val d = hypot(a.x - q[0], a.z - q[1])
                    assertTrue("brincó $d m en un cuadro, ${a.x} ${a.z}", d < 0.25f)
                    assertTrue("atravesó una pared en ${a.x}, ${a.z}", mundo.libre(q[0], 1f, q[1], a.x, 1f, a.z) >= 1f)
                    assertTrue(a.modelo !in ReglasGente.NINOS)
                    if (i % 10 != 0) continue
                    if (mundo.plan.bultos.cerca(a.x, a.z, -0.08f)) enBulto++
                    if (e.actores.any { it !== a && hypot(it.x - a.x, it.z - a.z) < 0.3f }) encimados++
                }
            }
        }
        println("caminantes: $vistos cuadros de persona, ${encimados * 1000L / vistos} por mil encimados, ${enBulto * 1000L / vistos} por mil dentro de un bulto")
        assertTrue(vistos > 50_000)
        assertTrue("se enciman: $encimados de $vistos", encimados * 10 < vistos * 0.02f)
        assertTrue("atraviesan muebles: $enBulto de $vistos", enBulto * 10 < vistos * 0.01f)
    }

    @Test
    fun el_jugador_no_atraviesa_a_la_gente_pero_nadie_lo_encierra() {
        val p = esquinas(TipoCalle.AVENIDA, 1).first(); val e = escena(); repeat(60) { e.cuadro(p[0], p[1], 13, Calidad3d.ALTA) }
        val lejos = e.actores.first { it.pose == Pose3d.CAMINAR }
        repeat(20) { e.cuadro(lejos.x + 1.2f, lejos.z, 13, Calidad3d.ALTA) }
        val a = e.actores.minBy { hypot(it.x - e.jugador.x, it.z - e.jugador.z) }
        assertTrue("se mete en la gente", e.topaGente(a.x + 0.7f, a.z, a.x + 0.3f, a.z))
        assertTrue("no lo deja salir", !e.topaGente(a.x + 0.2f, a.z, a.x + 0.3f, a.z))
        assertTrue("choca con quien no está", !e.topaGente(a.x + 300f, a.z, a.x + 299.9f, a.z))
    }

    @Test
    fun la_camara_no_deja_al_jugador_escondido_detras_de_un_puesto() {
        var puestos = 0; var tapados = 0
        for (o in mundo.plan.objetosDePrueba()) {
            if (++puestos > 120) break
            // Parado dos metros y medio al norte del puesto, mirando al norte: el puesto queda entre él y la cámara.
            val s = Seguido3d().also { it.x = o.x; it.z = o.z - 2.8f }; val c = Camara3d(); c.mirarA(0f)
            repeat(90) { c.actualizar(1f / 30f, s, 2f, mundo.estorbos) }
            if (mundo.plan.bultos.vista(s.x, s.z, c.x, c.z) < 1f) tapados++
        }
        println("$tapados de $puestos puestos tapan al jugador"); assertTrue(puestos > 60)
        assertTrue("$tapados de $puestos", tapados < puestos * 0.05f)
    }
    private fun CiudadPlan.objetosDePrueba() = (-5..5).flatMap { i -> (-5..5).flatMap { j -> zona(i, j)?.objetos.orEmpty() } }.filter { it.modelo.startsWith("puesto_") }

    @Test
    fun nadie_aparece_ni_desaparece_a_la_vista() {
        val calle = mundo.plan.calles.filter { it.tipo == TipoCalle.AVENIDA && it.total > 150f && hypot(it.p[0], it.p[1]) < 900f }.maxBy { it.total }
        val q = FloatArray(4)
        for ((calidad, v) in listOf(Calidad3d.ALTA to 1.5f, Calidad3d.ALTA to 14f, Calidad3d.BAJA to 3.2f)) {
            val e = escena(); val c = Camara3d(); var s = 5f; var antes = emptySet<Actor3d>(); var malos = 0; var total = 0
            calle.en(s, q); c.mirarA(kotlin.math.atan2(q[2], -q[3]))
            val r = minOf(calidad.lejosDetalle, 75f)
            repeat(600) { i ->
                s += v / 30f; calle.en(s.coerceAtMost(calle.total), q); e.cuadro(q[0], q[1], 13, calidad); c.actualizar(1f / 30f, e.seguido, 2f) { _, _, _, _, _, _ -> 1f }
                val ahora = e.actores.filter { it.pose == Pose3d.CAMINAR || it.pose == Pose3d.QUIETO }.toSet()
                if (i > 20) for (a in (ahora - antes) + (antes - ahora)) { total++; if (c.veria(a.x, a.z, r * 0.7f) && hypot(a.x - q[0], a.z - q[1]) < r * 0.6f) malos++ }
                antes = ahora
            }
            println("$calidad a $v m/s: $total cambios, $malos a la vista")
            assertTrue("$malos de $total a la vista en $calidad a $v m/s", malos <= total * 0.1f)
        }
    }

    @Test
    fun nadie_se_para_frente_a_la_camara() {
        // El jugador quieto en medio de banquetas concurridas, mirando a lo largo: la gente pasa por un lado de la cámara.
        var tapan = 0; var cuadros = 0; val q = FloatArray(4)
        for (calle in mundo.plan.calles.filter { it.tipo == TipoCalle.CALLE && it.total > 60f && it.acera > 1.5f && hypot(it.p[0], it.p[1]) < 600f }.take(30)) {
            calle.en(calle.total / 2f, q); val d = calle.mitad + calle.acera * 0.55f; val x = q[0] - q[3] * d; val z = q[1] + q[2] * d
            if (mundo.enCampus(x, z) != null) continue
            val e = escena(); val c = Camara3d(); c.mirarA(kotlin.math.atan2(q[2], -q[3]))
            repeat(1200) { i ->
                e.cuadro(x, z, 13, Calidad3d.ALTA); c.actualizar(1f / 30f, e.seguido, 2f) { ax, ay, az, bx, by, bz -> mundo.libre(ax, ay, az, bx, by, bz) }
                if (i < 30) return@repeat
                cuadros++
                if (e.actores.any { a -> a !== e.jugador && a.pose == Pose3d.CAMINAR && distanciaARecta(a.x, a.z, c.x, c.z, x, z) < 0.25f }) tapan++
            }
        }
        println("alguien tapa al jugador en $tapan de $cuadros cuadros"); assertTrue(cuadros > 5000)
        assertTrue("tapan la cámara en $tapan de $cuadros cuadros", tapan < cuadros * 0.01f)
    }
    private fun distanciaARecta(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax; val dz = bz - az; val t = (((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz).coerceAtLeast(0.01f)).coerceIn(0f, 0.85f)
        return hypot(px - ax - dx * t, pz - az - dz * t)
    }

    @Test
    fun en_un_viaje_largo_nadie_sale_dos_veces() {
        // Cruza la ciudad de lado a lado: se olvidan los lugares que quedaron atrás sin repetir a quien sigue a la vista.
        val e = escena(); var x = -1400f; var juntos = 0; var vistos = 0
        while (x < 1400f) {
            x += 1f; e.cuadro(x, 300f + 120f * sin(x * 0.01f), 13, Calidad3d.ALTA)
            val l = e.actores.filter { it.pose == Pose3d.CAMINAR }; vistos += l.size
            for (i in l.indices) for (j in 0 until i) if (l[i].modelo == l[j].modelo && hypot(l[i].x - l[j].x, l[i].z - l[j].z) < 0.02f) juntos++
        }
        assertTrue(vistos > 5000); assertEquals(0, juntos)
    }

    @Test
    fun respeta_el_tope_de_cada_calidad_y_no_cuesta() {
        val p = esquinas(TipoCalle.AVENIDA, 1).first()
        for (c in Calidad3d.entries) {
            val e = escena(); repeat(200) { e.cuadro(p[0], p[1], 13, c) }
            assertTrue("$c: ${e.actores.size}", e.actores.size <= Caminantes3d.tope(c) + 1)
        }
        // Siempre son los mismos: la ciudad no cambia entre partidas.
        fun quienes(): List<String> { val e = escena(); repeat(30) { e.cuadro(p[0], p[1], 13, Calidad3d.MEDIA) }; return e.actores.map { it.modelo } }
        assertEquals(quienes(), quienes())
        val e = escena(); repeat(100) { e.cuadro(p[0], p[1], 13, Calidad3d.ALTA) }
        val t = System.nanoTime(); repeat(3000) { i -> e.cuadro(p[0] + sin(i * 0.01f) * 30f, p[1] + cos(i * 0.01f) * 30f, 13, Calidad3d.ALTA) }
        println("escena con caminantes: ${(System.nanoTime() - t) / 3000 / 1000} microsegundos por cuadro en la PC")
    }
}
