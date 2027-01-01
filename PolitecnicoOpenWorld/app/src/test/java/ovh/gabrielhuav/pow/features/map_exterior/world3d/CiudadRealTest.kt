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
    private val arte by lazy { paquete("objetos") }
    private val letreros by lazy { paquete("letreros") }
    private val modelos by lazy { Recursos3d.modelosDe(kit, 0) + Recursos3d.modelosDe(arte, 2) + Recursos3d.modelosDe(letreros, 3) }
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
    fun el_letrero_no_dice_edificios_del_campus_estando_afuera() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            val delCampus = m.campus.flatMap { c -> c.paquete.cabecera.lugares.map { it.n } + c.paquete.cabecera.nombre }.toSet()
            for (x in -700..700 step 20) for (z in -600..600 step 20) {
                val nombre = m.lugar(x.toFloat(), z.toFloat())
                if (m.enCampus(x.toFloat(), z.toFloat()) == null) assertTrue("«$nombre» afuera, en $x, $z", nombre !in delCampus)
                else assertTrue("«$nombre» adentro, en $x, $z", nombre in delCampus)
            }
        }
    }

    @Test
    fun parado_en_una_calle_con_nombre_dice_ese_nombre_y_casi_toda_la_ciudad_tiene_uno() {
        var buenas = 0; var todas = 0
        for (c in mundo.plan.calles) {
            if (c.nombre == null || !c.autos) continue
            val i = c.nPuntos / 2 - 1
            val x = (c.p[i * 2] + c.p[i * 2 + 2]) / 2f; val z = (c.p[i * 2 + 1] + c.p[i * 2 + 3]) / 2f
            if (mundo.enCampus(x, z) != null) continue
            todas++
            // Viniendo de ella misma: en un crucero la otra calle está igual de cerca.
            if (mundo.lugar(x, z, antes = c.nombre) == c.nombre) buenas++
        }
        assertTrue("$buenas de $todas", todas > 200 && buenas >= todas * 0.95)
        var con = 0; var total = 0
        for (x in -700..700 step 20) for (z in -600..600 step 20) {
            total++
            if (mundo.lugar(x.toFloat(), z.toFloat()) != null || Colonias3d.cerca(mundo.proy.lat(z.toFloat()), mundo.proy.lon(x.toFloat())) != null) con++
        }
        assertEquals("todo punto de la zona tiene calle o colonia", total, con)
    }

    @Test
    fun quien_cae_dentro_de_una_casa_sale_a_la_calle() {
        var casas = 0; var lejos = 0f
        for (enCoche in listOf(false, true)) for (l in mundo.plan.lotesCerca(0f, 0f, 700f).filterIndexed { i, _ -> i % 25 == 0 }) {
            if (!mundo.dentroDeCasa(l.cx, l.cz)) continue
            val p = mundo.afuera(l.cx, l.cz, enCoche) ?: throw AssertionError("sin salida en ${l.cx}, ${l.cz}")
            casas++; lejos = maxOf(lejos, kotlin.math.hypot(p[0] - l.cx, p[1] - l.cz))
            assertTrue(!mundo.dentroDeCasa(p[0], p[1]) && mundo.enCampus(p[0], p[1]) == null && (mundo.plan.rejilla.borde(p[0], p[1]) < 0f) == enCoche)
        }
        println("$casas casas; la salida más larga, $lejos m")
        assertTrue("solo $casas casas", casas > 60)
        val a = campus.cabecera.aparicion!!; assertEquals(null, mundo.afuera(a.x, a.z))
    }

    @Test
    fun los_coches_no_usan_las_calles_de_adentro_del_campus() {
        val q = FloatArray(4); val fuera = mundo.callesDeCampus; val autos = calles.red.filter { it.isForCars }.map { it.id }.toSet()
        val vetadas = mundo.plan.calles.filter { it.id in fuera && it.id in autos }
        assertTrue("ninguna calle de coche dentro", vetadas.isNotEmpty())
        // Las avenidas de alrededor traen un sentido encima del pasto del campus: por el otro sigue habiendo tráfico.
        val quedan = mundo.plan.calles.filter { it.id in autos && it.id !in fuera }
        for (n in vetadas.filter { it.tipo == TipoCalle.AVENIDA }.mapNotNull { it.nombre }.toSet() + "Avenida San Pablo Xalpa") {
            val m = quedan.filter { it.nombre == n }.sumOf { it.total.toDouble() }; println("$n: quedan $m m con coches")
            assertTrue("$n se queda sin coches", m > 300)
        }
        // Lo que sí usan casi no pisa el campus.
        var n = 0; var dentro = 0
        for (c in quedan) for (k in 0..20) { c.en(c.total * k / 20f, q); n++; if (mundo.enCampus(q[0], q[1]) != null) dentro++ }
        assertTrue("$dentro de $n puntos dentro", dentro < n * 0.01f)
    }

    @Test
    fun las_plazas_llevan_el_nombre_de_su_calle() {
        val plazas = mundo.plan.plazas.filter { mundo.enCampus(it[0], it[1]) == null }.map { mundo.lugar(it[0], it[1]).orEmpty() }
        println("plazas: $plazas")
        // Las que quedan entre andadores sin nombre no dicen nada propio: ahí el letrero da la colonia.
        assertTrue("$plazas", plazas.count { it.startsWith("Plaza ") } >= 5 && plazas.none { it.startsWith("Plaza Calle") || it.startsWith("Calle") || it.startsWith("Avenida") })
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
    fun todos_los_modelos_que_pide_la_ciudad_existen_en_su_paquete() {
        val delKit = kit.cabecera.modelos.map { it.n }.toSet(); val delArte = arte.cabecera.modelos.map { it.n }.toSet()
        assertTrue("en los dos paquetes: ${delKit intersect delArte}", (delKit intersect delArte).isEmpty())
        val pedidos = HashSet<String>()
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) for (i in -17..17) for (j in -17..17) m.plan.zona(i, j)?.objetos?.forEach { pedidos.add(it.modelo); pedidos.add(it.dibujo) }
        val delLetrero = letreros.cabecera.modelos.map { it.n }.toSet()
        assertTrue("faltan señales ${pedidos.filter { it.startsWith("poste_s") || it.startsWith("poste_r") } - delLetrero}", pedidos.none { (it.startsWith("poste_s") || it.startsWith("poste_r")) && it !in delLetrero })
        pedidos.removeAll(delLetrero)
        assertTrue("faltan ${pedidos - delKit - delArte}", (pedidos - delKit - delArte).isEmpty())
        println("modelos con la tercera textura en la calle: ${(pedidos intersect delArte).size} de ${delArte.size}")
    }

    private fun objetos(m: Mundo3d) = (-14..14).flatMap { i -> (-14..14).flatMap { j -> m.plan.zona(i, j)?.objetos.orEmpty() } }

    /** Los mapas de los campus son los oficiales: la ciudad no les siembra ni les pinta nada. */
    @Test
    fun la_ciudad_no_pone_nada_dentro_de_un_campus() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            val p = m.plan
            for (o in objetos(m)) {
                assertTrue("${o.modelo} dentro del campus en ${o.x}, ${o.z}", !p.excluido(o.x, o.z))
                // Una copa puede asomarse apenas sobre la barda, como las de siempre.
                val d = modelos[o.modelo]
                if (d == null || d.textura != 2) continue
                val r = d.parte.max[0] * o.k - 2.2f
                if (r > 0f) for (k in 0..7) { val t = k * 0.7853982f; assertTrue("${o.modelo} se mete al campus en ${o.x}, ${o.z}", !p.excluido(o.x + r * kotlin.math.cos(t), o.z + r * kotlin.math.sin(t))) }
            }
            for (i in -7..6) for (j in -7..6) pisos(m.zonaCiudad(i, j), Capa.MARCAS) { x, z, _, _ -> assertTrue("raya pintada dentro del campus en $x, $z", !adentro(m, x, z)) }
        }
    }

    /** Dentro del campus por más de lo que redondea la malla (guarda centímetros). */
    private fun adentro(m: Mundo3d, x: Float, z: Float) = listOf(-0.03f, 0.03f).all { m.plan.excluido(x + it, z) && m.plan.excluido(x, z + it) }

    /** Adentro de un campus solo se ve su suelo: el de la ciudad se corta en el perímetro y lo que sigue por debajo va más hondo. */
    @Test
    fun el_suelo_de_la_ciudad_termina_donde_empieza_el_campus() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            val c = m.campus[0].paquete; val n = 1000; val campus = IntArray(n * n) { -100 }
            fun lugar(x: Float, z: Float) = (kotlin.math.floor(x).toInt() + n / 2) * n + kotlin.math.floor(z).toInt() + n / 2
            // Las rampas y los escalones también son piso, aunque vayan con lo sólido; lo que pasa de medio metro ya es otra cosa.
            for (k in c.cabecera.zonas.indices) for (capa in intArrayOf(Capa.SUELO, Capa.SOLIDO, Capa.DETALLE)) pisos(c.malla(c.cabecera.zonas[k]), capa) { x, z, y, _ -> if (y < 60) lugar(x, z).let { campus[it] = maxOf(campus[it], y) } }
            var revisados = 0; val malos = ArrayList<String>()
            for (i in -7..6) for (j in -7..6) pisos(m.zonaCiudad(i, j), Capa.SUELO) { x, z, y, _ ->
                if (adentro(m, x, z)) { revisados++; if (y >= campus[lugar(x, z)] && campus[lugar(x, z)] > -100 || y > -14) malos.add("$x, $z a $y cm") }
            }
            assertTrue("no se revisó nada", revisados > 1000)
            println("${c.cabecera.id}: ${malos.size} m2 de ciudad a la vista adentro: ${malos.groupBy { it.split(',').let { p -> (p[0].toFloat() / 10).toInt() to (p[1].trim().split(' ')[0].toFloat() / 10).toInt() } }.mapValues { it.value.size }}")
            assertTrue("${malos.size} m2 de ciudad dentro del campus: ${malos.take(5)}", malos.isEmpty())
        }
    }

    /** Ninguna banqueta ni andador queda atravesado sobre el arroyo de otra calle. */
    @Test
    fun las_banquetas_no_cruzan_las_calles() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            var encima = 0; var total = 0
            for (i in -7..6) for (j in -7..6) pisos(m.zonaCiudad(i, j), Capa.SUELO) { x, z, y, _ ->
                if (y in 12..15) { total++; if (m.plan.rejilla.borde(x, z) < -0.3f && m.plan.calles[m.plan.rejilla.calleEn(x, z)].autos) encima++ }
            }
            println("banqueta sobre el arroyo: $encima de $total m2")
            assertTrue("$encima m2 de banqueta sobre el arroyo", encima < total * 0.005f)
        }
    }

    /** Los rótulos y señales van en la calle: ni uno se mete a un campus, que tiene los suyos. */
    @Test
    fun hay_rotulos_por_la_ciudad_y_ninguno_dentro_de_un_campus() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            var n = 0; var mas = 0
            for (i in -8..8) for (j in -8..8) {
                val z = m.zonaCiudad(i, j); val b = java.nio.ByteBuffer.wrap(z.vertices).order(java.nio.ByteOrder.LITTLE_ENDIAN); val t = java.nio.ByteBuffer.wrap(z.indices).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                val desde = z.capas[Capa.LETRERO * 2]; val cuantos = z.capas[Capa.LETRERO * 2 + 1]
                for (k in desde until desde + cuantos) {
                    val v = z.vDesde + (t.getShort(z.iDesde + k * 2).toInt() and 0xFFFF) * BYTES_VERTICE
                    val x = z.ox + b.getShort(v) * z.escala; val w = z.oz + b.getShort(v + 4) * z.escala
                    assertTrue("rótulo dentro del campus en $x, $w", !adentro(m, x, w))
                }
                n += cuantos / 3; mas = maxOf(mas, cuantos / 3)
            }
            println("rótulos: $n triángulos; la zona con más, $mas")
            assertTrue("casi no hay rótulos: $n", n > 3000)
        }
    }

    /** Ni islotes de banqueta en medio del arroyo: todo pedazo cortado toca algo más que asfalto. */
    @Test
    fun no_quedan_islotes_de_banqueta_en_el_arroyo() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            val piso = HashSet<Pair<Int, Int>>(); val sospechosos = ArrayList<Pair<Int, Int>>()
            for (i in -7..6) for (j in -7..6) pisos(m.zonaCiudad(i, j), Capa.SUELO) { x, z, y, _ ->
                if (y !in 12..15) return@pisos
                val c = kotlin.math.floor(x).toInt() to kotlin.math.floor(z).toInt(); piso.add(c)
                if (!m.plan.rejilla.enArroyo(x, z) && PulidoSuelo.islote(x, z, m.plan)) sospechosos.add(c)
            }
            // La punta de un camellón se adelgaza entre dos arroyos, pero sigue unida a su banqueta: esa no es isla.
            val islas = sospechosos.filter { s ->
                val junta = linkedSetOf(s); var k = 0
                while (k < junta.size && junta.size <= 3) { val (a, b) = junta.elementAt(k++); for (e in -1..1) for (g in -1..1) (a + e to b + g).let { if (it in piso) junta.add(it) } }
                junta.size <= 3
            }
            assertTrue("m2 de islote: $islas", islas.isEmpty())
        }
    }

    /** Un andador que pasa entre cuatro arroyos deja ahí un pedazo suelto: se quita y en su lugar va asfalto, no la tierra de abajo. */
    @Test
    fun el_hueco_que_deja_un_andador_se_tapa_con_asfalto() {
        fun calle(id: Long, tipo: TipoCalle, mitad: Float, vararg p: Float) = Calle3d(id, p, mitad, tipo)
        val calles = listOf(
            calle(1, TipoCalle.SERVICIO, 3f, -40f, 0f, 50f, 0f), calle(2, TipoCalle.SERVICIO, 3f, -40f, 7.4f, 50f, 7.4f),
            calle(3, TipoCalle.SERVICIO, 3f, 0f, -40f, 0f, 50f), calle(4, TipoCalle.SERVICIO, 3f, 7.4f, -40f, 7.4f, 50f),
            calle(5, TipoCalle.PEATONAL, 1f, -38f, 3.7f, 48f, 3.7f),
        )
        val plan = CiudadPlan(calles, emptyList(), emptyList())
        assertTrue("la prueba ya no arma un islote", PulidoSuelo.islote(3.7f, 3.7f, plan))
        val altos = HashSet<Int>(); val hueco = HashSet<Int>(); val asfalto = HashSet<Int>()
        pisos(CiudadMallas(plan) { null }.construir(0, 0), Capa.SUELO) { x, z, y, c ->
            if (x in 3.1f..4.3f && z in 3.1f..4.3f) { if (y > -4) { altos.add(y); hueco.add(c) } } else if (y in 0..2) asfalto.add(c)
        }
        assertEquals("se ve la tierra de abajo o quedó el islote", setOf(-1), altos)
        assertTrue("no se tapó con asfalto de junto: $hueco", asfalto.containsAll(hueco))
    }

    /** Todos los teléfonos ven la misma ciudad: con la misma semilla salen los mismos árboles, puestos y pisos. */
    @Test
    fun la_variedad_sale_igual_cada_vez() {
        val otra = armar(campus, calles)
        assertEquals(objetos(mundo).map { listOf(it.modelo, it.x, it.z, it.k) }, objetos(otra).map { listOf(it.modelo, it.x, it.z, it.k) })
        for (z in listOf(6 to 0, 0 to 5, -4 to -4, 7 to -1)) {
            val a = mundo.zonaCiudad(z.first, z.second); val b = otra.zonaCiudad(z.first, z.second)
            assertEquals(a.capas.toList(), b.capas.toList())
            assertTrue("la zona $z salió distinta", a.vertices.contentEquals(b.vertices))
        }
    }

    /** Dos materiales a la misma altura se mezclan en rayas que parpadean: el piso de más arriba es siempre de una sola celda. */
    @Test
    fun los_pisos_que_se_enciman_no_parpadean() {
        for (m in listOfNotNull(mundo, if (hayEscom) escom else null)) {
            val n = 800; val alto = IntArray(n * n) { -100 }; val celda = IntArray(n * n); val mezcla = BooleanArray(n * n)
            for (i in -7..6) for (j in -7..6) pisos(m.zonaCiudad(i, j), Capa.SUELO) { x, z, y, c ->
                val o = (kotlin.math.floor(x).toInt() + n / 2).let { a -> val b = kotlin.math.floor(z).toInt() + n / 2; if (a in 0 until n && b in 0 until n) a * n + b else -1 }
                if (o >= 0 && y > alto[o]) { alto[o] = y; celda[o] = c; mezcla[o] = false } else if (o >= 0 && y == alto[o] && c != celda[o]) mezcla[o] = true
            }
            val malos = mezcla.indices.filter { mezcla[it] }
            assertTrue("${malos.size} m2 parpadean, por ejemplo en ${malos.take(5).map { "${it / n - n / 2}, ${it % n - n / 2}" }}", malos.isEmpty())
        }
    }

    /** El mapa trae techumbres de más de mil metros cuadrados: sin columnas ni piso se ven flotando sobre el pasto. */
    @Test
    fun las_techumbres_tienen_columnas_y_no_estorban_en_la_calle() {
        val techos = (-20..20).flatMap { i -> (-20..20).flatMap { j -> mundo.plan.zona(i, j)?.huellas.orEmpty() } }.filter { it.clase == ClaseHuella.TECHO }
        assertTrue("ya no hay techumbres en el mapa", techos.size > 5)
        for (h in techos) {
            val c = h.columnas
            val cabe = (0..40).any { a -> (0..40).any { b -> val l = CiudadPlan.limites(h.p); val x = l[0] + (l[2] - l[0]) * a / 40f; val z = l[1] + (l[3] - l[1]) * b / 40f; dentroPoligono(h.p, x, z) && mundo.plan.rejilla.borde(x, z) > 0.4f } }
            assertTrue("la techumbre ${h.id} tiene ${c.size / 2} columnas", c.size >= 6 || !cabe)
            for (i in c.indices step 2) {
                assertTrue("columna sobre una calle en ${c[i]}, ${c[i + 1]}", mundo.plan.rejilla.borde(c[i], c[i + 1]) >= 0.3f)
                assertTrue("la columna se atraviesa", mundo.plan.bultos.cerca(c[i], c[i + 1], 0.1f))
            }
        }
        println("columnas por techumbre: ${techos.map { it.columnas.size / 2 }}")
    }

    /** Cada metro de lo que una zona tiene acostado en la capa [de], de cualquier textura: x, z, altura en centímetros y celda. */
    private fun pisos(z: MallaLista, de: Int, ver: (Float, Float, Int, Int) -> Unit) {
        val b = java.nio.ByteBuffer.wrap(z.vertices).order(java.nio.ByteOrder.LITTLE_ENDIAN); val t = java.nio.ByteBuffer.wrap(z.indices).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (capa in intArrayOf(de, Capa.con(de, 2))) for (k in z.capas[capa * 2] until z.capas[capa * 2] + z.capas[capa * 2 + 1] step 3) {
            val v = IntArray(3) { z.vDesde + (t.getShort(z.iDesde + (k + it) * 2).toInt() and 0xFFFF) * BYTES_VERTICE }
            // En centímetros: la ciudad guarda a 1 cm y los campus de Salones a medio.
            val y = kotlin.math.round(b.getShort(v[0] + 2) * z.escala * 100f).toInt()
            if (y > 35 || v.any { b.getShort(it + 2) != b.getShort(v[0] + 2) }) continue
            val x = FloatArray(3) { z.ox + b.getShort(v[it]) * z.escala }; val w = FloatArray(3) { z.oz + b.getShort(v[it] + 4) * z.escala }
            val area = (x[1] - x[0]) * (w[2] - w[0]) - (x[2] - x[0]) * (w[1] - w[0])
            if (kotlin.math.abs(area) < 0.01f) continue
            fun uv(o: Int, celdas: Int) = (v.sumOf { b.getShort(it + o).toInt() and 0xFFFF } / 3 * celdas) shr 16
            val c = capa * 1000 + uv(8, 16) * 8 + uv(10, 8)
            for (i in kotlin.math.floor(x.min()).toInt()..kotlin.math.ceil(x.max()).toInt()) for (j in kotlin.math.floor(w.min()).toInt()..kotlin.math.ceil(w.max()).toInt()) {
                val px = i + 0.513f; val pz = j + 0.517f
                val p = ((px - x[0]) * (w[2] - w[0]) - (x[2] - x[0]) * (pz - w[0])) / area; val q = ((x[1] - x[0]) * (pz - w[0]) - (px - x[0]) * (w[1] - w[0])) / area
                if (p >= 0f && q >= 0f && p + q <= 1f) ver(px, pz, y, c)
            }
        }
    }

    /** La espalda de un puesto da al arroyo: ahí también se ve el mostrador, no una caja lisa. */
    @Test
    fun los_puestos_nuevos_se_ven_por_los_dos_lados() {
        for (d in Recursos3d.modelosDe(arte, 2).values) {
            if (!d.nombre.startsWith("puesto") && !d.nombre.startsWith("carrito")) continue
            // Cuánto de la foto (de arriba abajo) cabe en la cara plana de atrás.
            val foto = (d.indices.indices step 3).map { t -> (0..2).map { d.indices[t + it].toInt() and 0xFFFF } }
                .filter { t -> t.all { d.pos[it * 3 + 2] < -0.18f } && t.maxOf { d.pos[it * 3 + 2] } - t.minOf { d.pos[it * 3 + 2] } < 0.01f }
                .maxOf { t -> (t.maxOf { d.uv[it * 2 + 1] } - t.minOf { d.uv[it * 2 + 1] }) * 8 }
            assertTrue("${d.nombre} solo muestra $foto de su foto por atrás", foto > 0.7f)
        }
    }

    @Test
    fun ningun_arbol_ni_puesto_se_repite_por_toda_la_ciudad() {
        for (familia in listOf("arbol", "puesto|carrito")) {
            val n = objetos(mundo).filter { Regex("($familia).*").matches(it.modelo) }.groupingBy { it.modelo }.eachCount()
            val total = n.values.sum(); val mas = n.maxByOrNull { it.value }!!
            println("$familia: $total de ${n.size} clases; el que más, ${mas.key} con ${mas.value * 100 / total} %")
            assertTrue("solo ${n.size} clases de $familia", n.size >= 16)
            assertTrue("${mas.key} es ${mas.value} de $total", mas.value < total * 0.2f)
        }
    }

    @Test
    fun los_modelos_nuevos_pisan_el_suelo_miden_lo_real_y_no_se_salen_de_su_celda() {
        for (d in Recursos3d.modelosDe(arte, 2).values) {
            val p = d.parte
            assertEquals("${d.nombre} no toca el suelo", 0f, p.min[1], 0.02f)
            for (t in d.indices.indices step 3) {
                val celdas = (0..2).map { val v = d.indices[t + it]; (d.uv[v * 2] * 16).toInt() to (d.uv[v * 2 + 1] * 8).toInt() }.toSet()
                assertEquals("${d.nombre} mezcla celdas en un triángulo", 1, celdas.size)
            }
            val ancho = p.max[0] - p.min[0]
            when {
                d.nombre.startsWith("puesto") -> { assertTrue("${d.nombre} mide $ancho", ancho in 2f..2.8f); assertTrue("${d.nombre} alto ${p.max[1]}", p.max[1] in 2f..2.6f) }
                d.nombre.startsWith("bote") || d.nombre == "contenedor_reciclaje" -> assertTrue("${d.nombre} alto ${p.max[1]}", p.max[1] in 0.8f..1.3f)
                d.nombre.startsWith("arbol") -> assertTrue("${d.nombre} alto ${p.max[1]}", p.max[1] in 4f..13.5f)
            }
        }
        assertTrue(modelos["arbol_jacaranda_flor"]!!.parte.max[1] in 7f..9f)
    }

    /** Se choca con lo que se ve: los círculos de cada modelo cubren lo que se dibuja a la altura de una persona, ni más ni menos. */
    @Test
    fun los_bultos_de_los_modelos_nuevos_son_del_tamano_de_lo_dibujado() {
        val seAtraviesan = setOf("arbusto_redondo", "arrayan", "bugambilia_blanca", "bugambilia_magenta", "bugambilia_naranja", "rosal", "hortensia", "lavanda", "agapando",
            "maguey_grande", "nopal_tunas", "pasto_seco_alto", "maleza")
        val puestos = objetos(mundo).map { it.modelo }.toSet() + objetos(escom).map { it.modelo }
        for (d in Recursos3d.modelosDe(arte, 2).values) {
            if (d.nombre !in puestos) continue
            // Rumbo pi: la izquierda del modelo queda en +x y su frente en +z, igual que en el archivo.
            val b = Bultos3d().deModelo(d.nombre, 0f, 0f, 3.1415927f)
            if (d.nombre in seAtraviesan) { assertEquals(d.nombre, 0, b.size); continue }
            assertTrue("${d.nombre} se atraviesa", b.isNotEmpty())
            // El órgano crece en una sola mata: se choca con el tallo, no con los brazos.
            if (d.nombre == "organo") continue
            val arbol = d.nombre.startsWith("arbol")
            val x = b.maxOf { it.x + it.r }; val z = b.maxOf { it.z + it.r }
            val (vx, vz) = if (arbol) tronco(d).let { it to it } else bajo(d)
            assertEquals("${d.nombre}: ancho del bulto", vx, x, if (arbol) 0.09f else 0.16f)
            assertEquals("${d.nombre}: fondo del bulto", vz, z, if (arbol) 0.09f else 0.2f)
        }
    }

    /** Medio ancho y medio fondo de lo que un modelo tiene a menos de 1.2 m del suelo. */
    private fun bajo(d: Modelo3d): Pair<Float, Float> {
        val v = (0 until d.nVertices).filter { d.pos[it * 3 + 1] < 1.2f }
        return v.maxOf { kotlin.math.abs(d.pos[it * 3]) } to v.maxOf { kotlin.math.abs(d.pos[it * 3 + 2]) }
    }

    /** Radio del tronco (lo sólido) a 60 cm del suelo. */
    private fun tronco(d: Modelo3d): Float {
        var r = 0f
        val ini = d.capas[Capa.SOLIDO * 2]
        for (t in ini until ini + d.capas[Capa.SOLIDO * 2 + 1] step 3) for (k in 0..2) {
            val a = d.indices[t + k] * 3; val b = d.indices[t + (k + 1) % 3] * 3
            val y0 = d.pos[a + 1]; val y1 = d.pos[b + 1]
            if ((y0 - 0.6f) * (y1 - 0.6f) >= 0f) continue
            val f = (0.6f - y0) / (y1 - y0)
            val x = d.pos[a] + (d.pos[b] - d.pos[a]) * f; val z = d.pos[a + 2] + (d.pos[b + 2] - d.pos[a + 2]) * f
            r = maxOf(r, sqrt(x * x + z * z))
        }
        return r
    }

    @Test
    fun afuera_de_cada_puerta_peatonal_hay_plaza_y_puestos_atendidos() {
        val p = mundo.plan
        for (puerta in mundo.campus[0].puertas) {
            fun lejos(x: Float, z: Float) = sqrt((x - puerta[0]) * (x - puerta[0]) + (z - puerta[1]) * (z - puerta[1]))
            assertTrue("sin plaza cerca de ${puerta.toList()}", p.plazas.any { lejos(it[0], it[1]) < 230f })
            val puestos = (-8..8).flatMap { i -> (-8..8).flatMap { j -> p.zona(i, j)?.objetos.orEmpty() } }
                .count { (it.modelo.startsWith("puesto") || it.modelo.startsWith("carrito")) && lejos(it.x, it.z) < 60f }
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
        val cabeza = """{"tipo":"ciudad","sellado":true,"zonas":[${zonas.joinToString(",")}],"faroles":[${faroles.joinToString(",")}],"vecinos":[${vecinos.joinToString(",")}]}""".toByteArray()
        val n = cabeza.size
        File(salida).writeBytes("P3D1".toByteArray() + byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte()) + cabeza + datos.toByteArray())
        println("ciudad exportada: ${datos.size() / 1024} KB, ${zonas.size} zonas, ${faroles.size} faroles")
        val porModelo = HashMap<String, Int>(); val porCapa = IntArray(Capa.TOTAL); val porUso = HashMap<String, Int>()
        for (i in -8..8) for (j in -8..8) {
            mundo.zonaCiudad(i, j).let { z -> for (c in 0 until Capa.TOTAL) porCapa[c] += z.capas[c * 2 + 1] / 3 }
            mundo.plan.zona(i, j)?.objetos?.forEach { o -> porModelo.merge(o.modelo, (modelos[o.modelo]?.indices?.size ?: 0) / 3, Int::plus) }
            mundo.plan.zona(i, j)?.lotes?.forEach { porUso.merge(it.uso.name + it.pisos, 1, Int::plus) }
        }
        println("triangulos por capa ${porCapa.toList()}; por modelo suelto ${porModelo.entries.sortedByDescending { it.value }.take(14)}; lotes ${porUso.entries.sortedByDescending { it.value }}")
    }
}
