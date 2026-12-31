package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

/** Arma en la PC las ciudades que ve el jugador, con los archivos reales de la app: la UAM Azc, donde empieza, y la ESCOM de la campaña. */
class CiudadRealTest {
    private val carpeta = File("src/main/assets")
    private fun paquete(n: String) = PaqueteP3d.leer(File(carpeta, "WORLD3D/$n.p3d").readBytes())!!

    private val calles by lazy { PaqueteCalles.leer(File(carpeta, PaqueteCalles.RUTA_UAM_AZC).readText())!! }
    private val campus by lazy { paquete("uam_azc") }
    private val kit by lazy { paquete("kit") }
    private val modelos by lazy { kit.cabecera.modelos.filter { it.nv > 0 }.associate { it.n to kit.modelo(it) } }
    private val mundo by lazy { armar(campus, calles) }

    private fun armar(campus: PaqueteP3d, calles: PaqueteCalles, cx: Float = 0f, cz: Float = 0f): Mundo3d {
        val proy = Proyeccion3d(campus.cabecera.lat0, campus.cabecera.lon0)
        val puesto = CampusPuesto(campus, 0f, 0f)
        val c = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, cx, cz, calles.datos)
        val plan = CiudadPlan(c, calles.huellas(proy), listOf(puesto.perimetro), puesto.puertas).also(puesto::registrarEn)
        return Mundo3d(proy, listOf(puesto), plan) { modelos[it] }
    }

    @Test
    fun la_ciudad_alrededor_de_la_uam_se_arma_completa() = revisarCiudad { mundo }

    @Test
    fun la_ciudad_alrededor_de_la_escom_se_arma_completa() {
        org.junit.Assume.assumeTrue(hayEscom)
        revisarCiudad { escom }
    }

    private val hayEscom get() = File(carpeta, "WORLD3D/escom.p3d").exists()

    private val escom by lazy { armar(paquete("escom"), PaqueteCalles.leer(File(carpeta, PaqueteCalles.RUTA_ESCOM).readText())!!) }

    private fun revisarCiudad(armada: () -> Mundo3d) {
        val t0 = System.nanoTime()
        val m = armada()
        val t1 = System.nanoTime()
        assertTrue("casi no hay lotes: ${m.plan.nLotes}", m.plan.nLotes > 1500)
        var triangulos = 0; var vertices = 0; var peor = 0; var zonas = 0
        for (i in -8..8) for (j in -8..8) {
            val z = m.zonaCiudad(i, j)
            revisar(z)
            triangulos += z.nIndices / 3; vertices += z.nVertices; peor = maxOf(peor, z.nIndices / 3); zonas++
        }
        val t2 = System.nanoTime()
        println("plan ${(t1 - t0) / 1_000_000} ms; ${m.plan.nLotes} lotes; $zonas zonas en ${(t2 - t1) / 1_000_000} ms; $triangulos triangulos, $vertices vertices; peor zona $peor triangulos")
        assertTrue("una zona pesa demasiado para gama baja: $peor", peor < 9000)
    }

    private fun revisar(z: MallaLista) {
        assertTrue(z.nVertices <= 65535)
        var suma = 0
        for (c in 0 until z.capas.size / 2) suma += z.capas[c * 2 + 1]
        assertEquals("las capas cubren todos los índices", z.nIndices, suma)
        for (k in 0 until z.nIndices) {
            val v = (z.indices[z.iDesde + k * 2].toInt() and 255) or ((z.indices[z.iDesde + k * 2 + 1].toInt() and 255) shl 8)
            if (v >= z.nVertices) throw AssertionError("índice $v fuera de ${z.nVertices}")
        }
    }

    @Test
    fun el_jugador_aparece_en_la_plaza_dentro_del_campus_y_no_en_una_pared() {
        val a = campus.cabecera.aparicion
        assertNotNull(a)
        assertNotNull(mundo.enCampus(a!!.x, a.z))
        val (poligonos, _) = mundo.colisionesCampus()
        val lat = mundo.proy.lat(a.z); val lon = mundo.proy.lon(a.x)
        assertTrue("aparece dentro de un edificio", poligonos.none { it.contains(lat, lon) })
        assertNotNull(mundo.lugar(a.x, a.z))
    }

    @Test
    fun a_los_edificios_de_los_campus_se_entra_por_puertas_libres() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            assertTrue("faltan puertas: ${m.puertas.size}", m.puertas.size >= 8)
            assertEquals("dos edificios comparten número", m.puertas.size, m.puertas.map { it.edificio }.toSet().size)
            val (poligonos, _) = m.colisionesCampus()
            for (p in m.puertas) {
                assertTrue("${p.nombre} cae en una pared", poligonos.none { it.contains(p.lugar.latitude, p.lugar.longitude) })
                val sala = ovh.gabrielhuav.pow.domain.models.zombie.GeneratedInteriors.idFor(
                    p.edificio, ovh.gabrielhuav.pow.domain.models.survival.SearchProfile.ESCUELA, p.ancho.toDouble(), p.fondo.toDouble(),
                )
                assertNotNull("${p.nombre} no tiene interior", ovh.gabrielhuav.pow.domain.models.zombie.GeneratedInteriors.build(sala))
            }
        }
    }

    @Test
    fun todos_los_modelos_que_pide_la_ciudad_existen_en_el_kit() {
        val nombres = kit.cabecera.modelos.map { it.n }.toSet()
        val pedidos = HashSet<String>()
        for (i in -17..17) for (j in -17..17) mundo.plan.zona(i, j)?.objetos?.forEach { pedidos.add(it.modelo) }
        assertTrue("faltan ${pedidos - nombres}", (pedidos - nombres).isEmpty())
    }

    @Test
    fun afuera_de_cada_puerta_peatonal_hay_plaza_y_puestos_atendidos() {
        val p = mundo.plan
        for (puerta in mundo.campus[0].puertas) {
            fun lejos(x: Float, z: Float) = sqrt((x - puerta[0]) * (x - puerta[0]) + (z - puerta[1]) * (z - puerta[1]))
            assertTrue("sin plaza cerca de ${puerta.toList()}", p.plazas.any { lejos(it[0], it[1]) < 230f })
            val puestos = (-8..8).flatMap { i -> (-8..8).flatMap { j -> p.zona(i, j)?.objetos.orEmpty() } }
                .count { (it.modelo.startsWith("puesto") || it.modelo == "carrito_helados") && lejos(it.x, it.z) < 60f }
            assertTrue("solo $puestos puestos afuera de ${puerta.toList()}", puestos >= 4)
        }
        // Quien atiende no puede quedar dentro del campus ni metido en una casa.
        for (i in -8..8) for (j in -8..8) p.zona(i, j)?.vecinos?.forEach { v ->
            assertTrue("${v.modelo} dentro del campus en ${v.x}, ${v.z}", !p.excluido(v.x, v.z))
            assertTrue("${v.modelo} dentro de una casa en ${v.x}, ${v.z}", p.lotesCerca(v.x, v.z, 30f).none { dentroPoligono(it.esquinas, v.x, v.z) })
        }
    }

    /** Cada 520 m la ciudad se vuelve a planear con otro centro: lo que se está viendo no puede convertirse en otra cosa. */
    @Test
    fun al_volver_a_planear_las_casas_a_la_vista_son_las_mismas() {
        fun casas(m: Mundo3d) = m.plan.lotesCerca(520f, 0f, 320f).map { listOf(it.cx, it.cz, it.ancho, it.fondo, it.uso, it.pisos) }.toSet()
        val antes = casas(mundo); val despues = casas(armar(campus, calles, 520f, 0f))
        val iguales = antes.count { it in despues } / antes.size.toFloat()
        println("al replanear: ${antes.size} casas a la vista, ${(iguales * 100).toInt()} % iguales")
        assertTrue("solo $iguales de las casas siguen igual", iguales > 0.97f)
    }

    @Test
    fun un_coche_se_lleva_el_puesto_y_al_levantarlo_todo_queda_igual() {
        val p = mundo.plan
        val puesto = (-8..8).flatMap { i -> (-8..8).flatMap { j -> p.zona(i, j)?.objetos.orEmpty() } }.first { it.modelo == "puesto_elotes" }
        val i = CiudadPlan.indice(puesto.x); val j = CiudadPlan.indice(puesto.z)
        fun quienAtiende() = p.zona(CiudadPlan.indice(puesto.x), CiudadPlan.indice(puesto.z))!!.vecinos.count { it.sinPuesto }
        val antes = mundo.zonaCiudad(i, j).nIndices
        val caidos = ArrayList<Objeto3d>()
        p.derribar(puesto.x, puesto.z, puesto.rumbo, 0.9f, 2.2f) { caidos.add(it) }
        assertTrue("no se cayó el puesto", puesto in caidos && puesto.tirado)
        assertTrue("sigue dibujado en la calle", mundo.zonaCiudad(i, j).nIndices < antes)
        assertTrue("nadie corre", quienAtiende() > 0)
        // Pasar otra vez por ahí no lo tumba dos veces.
        val otra = ArrayList<Objeto3d>()
        p.derribar(puesto.x, puesto.z, puesto.rumbo, 0.9f, 2.2f) { otra.add(it) }
        assertTrue(otra.isEmpty())
        caidos.forEach { it.tumbar(false) }
        assertEquals(antes, mundo.zonaCiudad(i, j).nIndices)
        assertEquals(0, quienAtiende())
    }

    @Test
    fun la_camara_choca_con_los_edificios() {
        val l = mundo.plan.todosLosLotes().first { it.alto > 4f }
        val e = l.esquinas
        val cx = (e[0] + e[2] + e[4] + e[6]) / 4f; val cz = (e[1] + e[3] + e[5] + e[7]) / 4f
        val dx = l.cx - cx; val dz = l.cz - cz; val k = 6f / sqrt(dx * dx + dz * dz)
        assertTrue(mundo.libre(l.cx + dx * k, 1.5f, l.cz + dz * k, cx, 1.5f, cz) < 0.99f)
    }

    /** Solo corre con `-Dmundo3d.exportar=<ruta>`: deja la ciudad en un P3D1 para revisarla en la PC con tools/mundo3d/visor. */
    @Test
    fun exportar_para_el_visor() {
        val salida = System.getProperty("mundo3d.exportar") ?: return
        exportar(mundo, salida)
        if (hayEscom) exportar(escom, salida.replace(".p3d", "_escom.p3d"))
    }

    private fun exportar(mundo: Mundo3d, salida: String) {
        val datos = java.io.ByteArrayOutputStream()
        val zonas = ArrayList<String>(); val faroles = ArrayList<String>()
        for (i in -8..8) for (j in -8..8) {
            mundo.plan.farolesDe(i, j)?.forEach { faroles.add("[${it[0]},${it[1]}]") }
            val z = mundo.zonaCiudad(i, j)
            if (z.nIndices == 0) continue
            val v = datos.size(); datos.write(z.vertices, z.vDesde, z.nVertices * BYTES_VERTICE)
            val k = datos.size(); datos.write(z.indices, z.iDesde, z.nIndices * 2)
            val capas = (0 until z.capas.size / 2).joinToString(",") { "[${z.capas[it * 2]},${z.capas[it * 2 + 1]}]" }
            zonas.add("""{"n":"$i,$j","x":${z.ox},"z":${z.oz},"escala":${z.escala},"v":$v,"nv":${z.nVertices},"i":$k,"ni":${z.nIndices},"capas":[$capas],"min":[${z.min.joinToString(",")}],"max":[${z.max.joinToString(",")}]}""")
        }
        val vecinos = ArrayList<String>()
        for (i in -8..8) for (j in -8..8) mundo.plan.zona(i, j)?.vecinos?.forEach { vecinos.add("""{"m":"${it.modelo}","x":${it.x},"y":${it.y},"z":${it.z},"r":${it.rumbo},"p":"${it.pose}","v":${it.vuelta},"s":${it.paso}}""") }
        println("plazas ${mundo.plan.plazas.map { p -> "(%.0f, %.0f)".format(p[0], p[1]) }}; ${vecinos.size} vecinos; ${mundo.plan.bultos.n} bultos; puertas ${mundo.campus[0].puertas.map { "(%.0f, %.0f)".format(it[0], it[1]) }}")
        val cabeza = """{"tipo":"ciudad","zonas":[${zonas.joinToString(",")}],"faroles":[${faroles.joinToString(",")}],"vecinos":[${vecinos.joinToString(",")}]}""".toByteArray()
        val n = cabeza.size
        File(salida).writeBytes("P3D1".toByteArray() + byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte()) + cabeza + datos.toByteArray())
        println("ciudad exportada: ${datos.size() / 1024} KB, ${zonas.size} zonas, ${faroles.size} faroles")
        val porModelo = HashMap<String, Int>(); val porCapa = IntArray(Capa.TOTAL); val porUso = HashMap<String, Int>()
        for (i in -8..8) for (j in -8..8) {
            mundo.zonaCiudad(i, j).let { z -> for (c in 0 until Capa.TOTAL) porCapa[c] += z.capas[c * 2 + 1] / 3 }
            mundo.plan.zona(i, j)?.objetos?.forEach { o -> porModelo.merge(o.modelo, (kit.cabecera.modelos.firstOrNull { it.n == o.modelo }?.ni ?: 0) / 3, Int::plus) }
            mundo.plan.zona(i, j)?.lotes?.forEach { porUso.merge(it.uso.name + it.pisos, 1, Int::plus) }
        }
        println("triangulos por capa ${porCapa.toList()}; por modelo suelto ${porModelo.entries.sortedByDescending { it.value }.take(14)}; lotes ${porUso.entries.sortedByDescending { it.value }}")
    }
}
