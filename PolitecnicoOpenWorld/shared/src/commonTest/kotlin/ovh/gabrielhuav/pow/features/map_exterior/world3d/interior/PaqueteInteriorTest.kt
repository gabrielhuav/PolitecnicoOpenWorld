package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.BYTES_VERTICE
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Capa
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Celda
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Malla3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MallaLista
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Marca3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Normal3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import kotlin.io.encoding.Base64
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un edificio inventado de 12 × 8 m: dos pisos iguales, cada uno con un salón y un vestíbulo, y una escalera en U que los une. */
class PaqueteInteriorTest {
    private fun abrir(b: ByteArray = EdificioDePrueba.bytes()): PaqueteInterior = when (val r = PaqueteInterior.leer(b)) {
        is LecturaInterior.Listo -> r.paquete
        is LecturaInterior.Rechazado -> error(r.motivo)
    }

    private fun motivo(b: ByteArray): String = assertIs<LecturaInterior.Rechazado>(PaqueteInterior.leer(b)).motivo

    @Test
    fun abre_el_edificio_con_sus_mallas_iguales_a_como_se_hicieron() {
        val p = abrir()
        assertEquals("escom_X", p.id); assertEquals("Edificio de prueba", p.nombre)
        assertEquals(12f, p.ancho); assertEquals(8f, p.fondo); assertEquals(2, p.nNiveles)
        assertEquals(listOf("int_escom_X_0", "int_escom_X_1"), p.datos.niveles.map { it.sala })
        assertEquals(EdificioDePrueba.mallas.size, p.piezas.size)
        p.piezas.forEachIndexed { i, q ->
            val a = EdificioDePrueba.mallas[i]; val m = q.malla
            assertContentEquals(a.vertices.copyOfRange(a.vDesde, a.vDesde + a.nVertices * BYTES_VERTICE), m.vertices.copyOfRange(m.vDesde, m.vDesde + m.nVertices * BYTES_VERTICE), "vértices de la zona $i")
            assertContentEquals(a.indices.copyOfRange(a.iDesde, a.iDesde + a.nIndices * 2), m.indices.copyOfRange(m.iDesde, m.iDesde + m.nIndices * 2), "triángulos de la zona $i")
            assertContentEquals(a.capas, m.capas, "capas de la zona $i")
        }
        assertEquals(TipoEscalera.U, p.escaleras.single().tipo)
        assertEquals("calle", p.datos.puertas.single().id); assertEquals("escom_Y", p.datos.puentes.single().hacia)
        assertEquals(listOf("sentado", "de_pie"), p.datos.gente.map { it.pose })
        assertTrue(p.datos.muebles.single().registrable); assertEquals("tubo", p.datos.lamparas.single().tipo)
        assertEquals("Salón 2009", p.lugarEn(0, 2f, 2f)?.letrero); assertEquals("Salón 2109", p.lugarEn(1, 2f, 2f)?.letrero)
        assertNull(p.lugarEn(0, 0.5f, 0.5f))
    }

    @Test
    fun suelo_techo_muro_y_mueble_en_un_punto_y_un_piso() {
        val p = abrir()
        assertEquals(0f, p.suelo(0, 2f, 2f)); assertEquals(3.4f, p.suelo(1, 2f, 2f))
        assertEquals(3.1f, p.techo(0, 2f, 2f)); assertEquals(6.5f, p.techo(1, 2f, 2f))
        assertEquals(2.1f, p.techo(0, 5.05f, 4f), 1e-3f, "bajo el dintel de la puerta")
        assertEquals(6.5f, p.techo(0, 8f, 3f), 1e-3f, "el cubo de la escalera está abierto hasta arriba")
        assertTrue(p.muro(0, 5.05f, 2f)); assertFalse(p.muro(0, 5.05f, 4f), "la puerta del salón"); assertFalse(p.muro(0, 4.9f, 2f))
        assertTrue(p.bloquea(0, 4.9f, 2f), "junto al muro no cabe el cuerpo"); assertFalse(p.bloquea(0, 4.6f, 2f)); assertFalse(p.bloquea(0, 5.05f, 4f))
        assertEquals(0.75f, p.mueble(0, 2.5f, 5.3f), 1e-3f, "la mesa"); assertEquals(0f, p.mueble(0, 1.9f, 5.3f)); assertTrue(p.bloquea(0, 1.9f, 5.3f))
        assertEquals(PaqueteInterior.ALTO_MUEBLE, p.mueble(1, 2.5f, 5.3f), "un mueble sin altura")
        for (q in listOf(-1f, 12f, 99f, Float.NaN, Float.POSITIVE_INFINITY)) { assertTrue(p.muro(0, q, 4f) && p.bloquea(1, 4f, q)); assertEquals(0f, p.suelo(0, q, q)) }
        assertEquals(p.suelo(1, 2f, 2f), p.suelo(7, 2f, 2f), "un piso que no existe es el último")
    }

    @Test
    fun la_escalera_en_u_sube_y_baja_sin_brincos() {
        val p = abrir(); val ruta = listOf(8.1f to 6f, 8.1f to 1.6f, 9.5f to 1.6f, 9.5f to 6f)
        assertEquals(1, caminar(p, 0, ruta), "sube por la izquierda y sale en el primer piso")
        assertEquals(0, caminar(p, 1, ruta.reversed()), "y de regreso a la planta baja")
        // Ir y venir sobre la línea del descanso cambia de piso cada vez y no mueve la altura.
        var nivel = 0; var x = 8.7f
        repeat(9) {
            val n = if (x < 8.8f) 8.95f else 8.7f
            nivel = cruzar(p, nivel, x, 1.6f, n, 1.6f); x = n
            assertEquals(if (x > 8.8f) 1 else 0, nivel); assertEquals(1.7f, p.suelo(nivel, x, 1.6f), 0.011f)
        }
        assertTrue(p.bloquea(0, 9.5f, 4f), "desde la planta baja no se entra al tramo que llega de arriba")
        assertTrue(p.escaleras.single().lado(9f, 1.6f) > 0f && p.escaleras.single().lado(8f, 1.6f) < 0f)
    }

    /** Camina en pasos de 10 cm, revisa que el cuerpo quepa y que la altura no brinque más que un escalón, y devuelve el piso final. */
    private fun caminar(t: TerrenoInterior, desde: Int, ruta: List<Pair<Float, Float>>): Int {
        var nivel = desde; var (x, z) = ruta.first(); var y = t.suelo(nivel, x, z)
        for ((mx, mz) in ruta.drop(1)) {
            val pasos = ceil(hypot(mx - x, mz - z) / 0.1f).toInt(); val dx = (mx - x) / pasos; val dz = (mz - z) / pasos
            repeat(pasos) {
                nivel = cruzar(t, nivel, x, z, x + dx, z + dz); x += dx; z += dz
                assertFalse(t.bloquea(nivel, x, z), "no cabe en ($x, $z) del piso $nivel")
                val h = t.suelo(nivel, x, z)
                assertTrue(abs(h - y) < 0.18f, "brinco de $y a $h en ($x, $z)"); y = h
            }
        }
        return nivel
    }

    /** La regla del cambio de piso tal como está escrita en [EscaleraInterior]. */
    private fun cruzar(t: TerrenoInterior, nivel: Int, ax: Float, az: Float, bx: Float, bz: Float): Int {
        for (e in t.escaleras) {
            val s = e.lado(ax, az); val q = e.lado(bx, bz)
            if ((s > 0f) == (q > 0f)) continue
            val f = s / (s - q); val c = e.cambio; val lx = c[2] - c[0]; val lz = c[3] - c[1]
            val u = ((ax + (bx - ax) * f - c[0]) * lx + (az + (bz - az) * f - c[1]) * lz) / (lx * lx + lz * lz)
            if (u < 0f || u > 1f) continue
            if (q > 0f && nivel == e.de) return e.a
            if (q <= 0f && nivel == e.a) return e.de
        }
        return nivel
    }

    @Test
    fun cada_punto_cae_en_su_celda_y_solo_se_dibuja_lo_que_se_ve() {
        val p = abrir()
        assertEquals(0, p.celdaEn(0, 2f, 2f)); assertEquals(1, p.celdaEn(0, 6f, 2f)); assertEquals(2, p.celdaEn(0, 8f, 3f)); assertEquals(3, p.celdaEn(1, 8f, 3f))
        assertEquals(0, p.celdaEn(0, 5.06f, 4f, antes = 0), "en el vano se queda la que traía"); assertEquals(1, p.celdaEn(0, 5.06f, 4f, antes = 1))
        assertEquals(1, p.celdaEn(0, 5.11f, 4f), "sin una anterior, la más cercana"); assertEquals(5, p.celdaEn(1, 2f, 2f, antes = 0), "la de otro piso no sirve")
        assertTrue(p.seVe(0, 0) && p.seVe(0, 1)); assertFalse(p.seVe(0, 2) || p.seVe(0, -1) || p.seVe(-1, 0) || p.seVe(99, 0))

        val m = MiradaInterior().apply { x = 2f; y = 1.6f; z = 2f; celda = 0; celdaCamara = 0 }
        fun dibujadas() = p.piezas.indices.filter { p.seDibuja(m, p.piezas[it]) }
        assertEquals(listOf(0, 1), dibujadas(), "desde el salón: el salón y el vestíbulo")
        m.celdaCamara = 1
        assertEquals(listOf(0, 1, 2, 5), dibujadas(), "con la cámara en el vestíbulo también la escalera y la calle")
        m.vista = Vista3d.CHINATOWN; m.celdaCamara = 0
        assertEquals(listOf(0, 1, 2, 5), dibujadas(), "desde arriba, todo el piso y nada de más arriba")
        m.nivel = 1
        assertEquals(listOf(2, 3, 4, 5), dibujadas())

        m.vista = Vista3d.TERCERA; m.nivel = 0
        val malla = p.piezas[0].malla
        val cerca = PiezaInterior(0, 0, 0, "sala", malla, distMax = 8f); val lejos = PiezaInterior(0, 0, 0, "sala", malla, distMin = 8f)
        assertTrue(p.seDibuja(m, cerca)); assertFalse(p.seDibuja(m, lejos))
        m.x = malla.max[0] + 9f
        assertFalse(p.seDibuja(m, cerca)); assertTrue(p.seDibuja(m, lejos))
    }

    @Test
    fun un_archivo_cortado_o_danado_se_rechaza_con_su_motivo() {
        val b = EdificioDePrueba.bytes()
        for (n in listOf(0, 3, 7, 8, 15, 16, 200, b.size / 2, b.size - 9, b.size - 1)) {
            val m = motivo(b.copyOf(n))
            assertTrue(if (n < 8) "no es un paquete" in m else "cortado" in m, "con $n bytes dijo: $m")
        }
        assertTrue("no es un paquete" in motivo(ByteArray(400) { 7 }))
        for (o in 8 until b.size - 8 step 397) {
            val m = motivo(b.copyOf().also { it[o] = (it[o] + 1).toByte() })
            assertTrue("dañado" in m, "con el byte $o cambiado dijo: $m")
        }
    }

    @Test
    fun un_paquete_mal_hecho_se_rechaza_y_dice_que_trae_mal() {
        val casos = listOf(
            ("\"version\":1" to "\"version\":2") to "versión 2",
            ("\"interior\":{" to "\"otra\":{") to "interior",
            ("\"columnas\":96,\"filas\":64,\"niveles\"" to "\"columnas\":960,\"filas\":64,\"niveles\"") to "el mapa se sale",
            ("\"columnas\":96,\"filas\":64,\"niveles\"" to "\"columnas\":-1,\"filas\":64,\"niveles\"") to "rectángulo imposible",
            ("\"tipo\":\"u\"" to "\"tipo\":\"caracol\"") to "caracol",
            ("\"de\":0,\"a\":1" to "\"de\":0,\"a\":2") to "escalera U1",
            ("\"ve\":[1]" to "\"ve\":[70]") to "celda 0",
            ("\"nivel\":0,\"hasta\":1,\"celda\":2" to "\"nivel\":0,\"hasta\":4,\"celda\":2") to "zona 2",
            ("\"techo\":3.1" to "\"techo\":-3") to "piso 0",
            ("\"nivel\":1,\"m\":\"mesa\"" to "\"nivel\":5,\"m\":\"mesa\"") to "mueble",
            ("\"clave\":\"X\"" to "\"llave\":\"X\"") to "clave",
            ("\"hacia\":\"escom_Y\"" to "\"hacia\":\"\"") to "puente P1",
            ("\"ni\":6," to "\"ni\":9000000,") to "zona 0",
            ("\"nv\":4," to "\"nv\":2,") to "vértice que no existe",
        )
        for ((cambio, dice) in casos) {
            val t = EdificioDePrueba.encabezado(); val q = t.replaceFirst(cambio.first, cambio.second)
            assertFalse(t == q, "el encabezado de prueba ya no trae ${cambio.first}")
            val m = motivo(EdificioDePrueba.bytes(q))
            assertTrue(dice in m, "con ${cambio.second} dijo: $m")
        }
    }

    @Test
    fun ningun_encabezado_revuelto_tira_la_app() {
        val t = EdificioDePrueba.encabezado(); val r = Random(2009); val revoltijo = "0123456789-.,:\"[]{}eE"; var abiertos = 0
        repeat(400) {
            val q = StringBuilder(t)
            repeat(1 + r.nextInt(3)) { q[r.nextInt(q.length)] = revoltijo[r.nextInt(revoltijo.length)] }
            val p = (PaqueteInterior.leer(EdificioDePrueba.bytes(q.toString())) as? LecturaInterior.Listo)?.paquete ?: return@repeat
            abiertos++
            for (nivel in 0..2) repeat(20) {
                val x = r.nextFloat() * 20f - 4f; val z = r.nextFloat() * 20f - 4f
                p.suelo(nivel, x, z); p.techo(nivel, x, z); p.mueble(nivel, x, z); p.bloquea(nivel, x, z); p.lugarEn(nivel, x, z)
                p.seVe(p.celdaEn(nivel, x, z), p.celdaEn(0, z, x, 1))
            }
        }
        assertTrue(abiertos in 20..380, "la prueba debe abrir unos y rechazar otros; abrió $abiertos")
    }

    @Test
    fun lo_que_escribe_la_herramienta_de_node_abre_igual() {
        val p = abrir(Base64.decode(HECHO_CON_NODE)); val m = p.piezas.single().malla
        assertEquals("Edificio Z · prueba", p.nombre); assertEquals(2f, p.ancho); assertEquals(8, m.nVertices); assertEquals(4, m.triangulos)
        assertEquals(6, m.capas[Capa.SOLIDO * 2 + 1]); assertEquals(6, m.capas[Capa.OBJETO * 2 + 1])
        fun corto(k: Int, o: Int) = (m.vertices[m.vDesde + k * BYTES_VERTICE + o].toInt() and 255) or (m.vertices[m.vDesde + k * BYTES_VERTICE + o + 1].toInt() shl 8)
        assertEquals(-75, corto(0, 0), "75 cm a la izquierda del origen de su zona"); assertEquals(240, corto(2, 2))
        // La marca y la normal que junta la herramienta son las mismas que junta el juego.
        assertEquals(Normal3d.deMundo(Marca3d.VENTANA, 0f, 0f, 1f), corto(0, 6)); assertEquals(Normal3d.deMundo(Marca3d.NORMAL, 0f, -1f, 0f), corto(4, 6))
        assertEquals(128, m.vertices[m.vDesde + 15].toInt() and 255, "la luz de ventana")
        assertTrue(p.muro(0, 0.1f, 0.5f)); assertFalse(p.bloquea(0, 1f, 0.5f)); assertEquals(PaqueteInterior.ALTO_MUEBLE, p.mueble(0, 0.7f, 0.5f))
    }

    @Test
    fun la_suma_es_la_misma_de_zip_y_de_node() =
        assertEquals(0xCBF43926.toInt(), "123456789".encodeToByteArray().let { PaqueteInterior.suma(it, it.size) })
}

/** Un cuarto de 2 × 1 m hecho con p3d.mjs de verdad, siguiendo la x-receta de tools/mundo3d/interiores/esquema.json. */
private const val HECHO_CON_NODE =
    "UDNEMjwCAAB7InRpcG8iOiJpbnRlcmlvciIsImlkIjoidWFtX2F6Y19aIiwibm9tYnJlIjoiRWRpZmljaW8gWiDCtyBwcnVlYmEiLCJpbnRlcmlvciI6eyJ2ZXJzaW9uIjoxLCJjYW1wdXMiOiJ1YW" +
    "1fYXpjIiwiY2xhdmUiOiJaIiwiZ2lybyI6MCwiY29sdW1uYXMiOjE2LCJmaWxhcyI6OCwibml2ZWxlcyI6W3sic2FsYSI6ImludF91YW1fYXpjX1pfMCIsInBpc28iOjAsIm5vbWJyZSI6IlBsYW50" +
    "YSBiYWphIiwiY29ydG8iOiJQQiIsInkiOjAsInRlY2hvIjoyLjQsIm1hcGEiOjE1MiwiZW50cmFkYSI6eyJ4IjoxLCJ6IjowLjV9fV0sImNlbGRhcyI6W3sibml2ZWwiOjAsInAiOlswLDAsMiwwLD" +
    "IsMSwwLDFdfV0sInBhcnRlcyI6W3sibml2ZWwiOjAsImNlbGRhIjowfV19LCJ6b25hcyI6W3sieCI6MSwieiI6MC41LCJlc2NhbGEiOjAuMDEsInYiOjAsIm52Ijo4LCJpIjoxMjgsIm5pIjoxMiwi" +
    "Y2FwYXMiOltbMCwwXSxbMCwwXSxbMCw2XSxbNiwwXSxbNiwwXSxbNiwwXSxbNiwwXSxbNiwwXSxbNiw2XSxbMTIsMF0sWzEyLDBdLFsxMiwwXV0sIm1pbiI6WzAuMjUsMCwwLjI1XSwibWF4IjpbMS" +
    "43NSwyLjQsMC43NV19XX0gIJUsACsALAArAAEAAQABAAEAAOAAAAAAAAAAAQAAAAAAMQAAAAAAZAAAAAAAAAAAAPIAAADuAAAA+QAAAAEAAAAgwAC/AMAAv4AfAB8AHwAfQQB/AIAAfwDAAD8APwA/" +
    "AMgAAAC4AAAAvwAAAMEAAACoAAAA2AAAAIAAAACAAAAA/AAAAwEACAcGCAYF/wAAAAAAAAAAAAAAAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwAAAAUAAAAAAAAAAAMDAwMAAAAFAA" +
    "AAAAAAAAADAwMDAAAABQAAAAAAAAAAAwMDAwAAAAUAAAAAAAAAAAMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwNGSU4xAShWww=="

/** Escribe el edificio de prueba byte por byte, como lo hace la herramienta. */
internal object EdificioDePrueba {
    private const val C = 96
    private const val F = 64
    private const val LADO = 0.125f
    private const val FUERA = CuadroInterior.BLOQUEA or CuadroInterior.MURO

    /** Un cuadro de pared por pieza: salón PB, vestíbulo PB, escalera, vestíbulo P1, salón P1 y el exterior. */
    val mallas: List<MallaLista> = listOf(0f to 1f, 0f to 5f, 0f to 7.5f, 3.4f to 5f, 3.4f to 1f, 0f to 11f).map { (y, x) ->
        Malla3d(6f, 4f).apply { pared(Capa.SOLIDO, Celda.liso, x, 1f, x + 1f, 1f, y, y + 3f, 0xC8BFA8) }.lista()
    }

    private val mapas: List<ByteArray> = listOf(
        plano(0), plano(1),
        alturas(21, 32) { i, j -> val z = 1f + (j + 0.5f) * LADO; if (z < 2.25f) 1.7f else if (i < 10) 1.7f * (5f - z) / 2.75f else null },
        alturas(21, 32) { i, j -> val z = 1f + (j + 0.5f) * LADO; if (z < 2.25f) 1.7f else if (i > 10) 1.7f + 1.7f * (z - 2.25f) / 2.75f else null },
        ByteArray(21 * 32) { 130.toByte() }, ByteArray(10) { 42 }, ByteArray(12 * 6) { 15 },
    )

    private fun alturas(c: Int, f: Int, y: (Int, Int) -> Float?) = ByteArray(c * f) { n -> (y(n % c, n / c)?.let { (it / 0.02f).roundToInt() } ?: PaqueteInterior.SIN_DATO).toByte() }

    private fun plano(nivel: Int): ByteArray {
        val m = ByteArray(C * F) { FUERA.toByte() }
        fun pintar(x0: Float, z0: Float, x1: Float, z1: Float, v: Int) {
            for (j in (z0 / LADO).roundToInt() until (z1 / LADO).roundToInt()) for (i in (x0 / LADO).roundToInt() until (x1 / LADO).roundToInt()) m[j * C + i] = v.toByte()
        }
        pintar(1f, 1f, 11f, 7f, 0)
        pintar(5f, 1f, 5.125f, 7f, CuadroInterior.MURO); pintar(5f, 3.5f, 5.125f, 4.75f, 0)
        pintar(7.375f, 1f, 7.5f, 5f, CuadroInterior.MURO); pintar(10.125f, 1f, 10.25f, 5f, CuadroInterior.MURO)
        pintar(8.75f, 2.25f, 8.875f, 5f, CuadroInterior.MUEBLE)
        // El tramo que en este piso no existe está cerrado.
        if (nivel == 0) pintar(8.875f, 2.25f, 10.125f, 5f, CuadroInterior.MURO) else pintar(7.5f, 2.25f, 8.75f, 5f, CuadroInterior.MURO)
        pintar(2f, 5f, 3.5f, 5.75f, CuadroInterior.MUEBLE)
        val s = m.copyOf()
        for (j in 0 until F) for (i in 0 until C) {
            var topa = false
            for (b in -2..2) for (a in -2..2) if (a * a + b * b <= 4) { val q = i + a; val r = j + b; if (q !in 0 until C || r !in 0 until F || m[r * C + q].toInt() and 6 != 0) topa = true }
            if (topa) s[j * C + i] = (s[j * C + i].toInt() or CuadroInterior.BLOQUEA).toByte()
        }
        return s
    }

    private fun par(n: Int) = n + (4 - n % 4) % 4

    private val bloque: ByteArray
    private val zonas: String
    private val donde: List<Int>

    init {
        val trozos = ArrayList<ByteArray>(); var o = 0
        zonas = mallas.joinToString(",") { m ->
            val v = o; val i = o + m.nVertices * BYTES_VERTICE
            trozos.add(cifrar(m)); o = i + par(m.nIndices * 2)
            val capas = (0 until Capa.TOTAL).joinToString(",") { "[${m.capas[it * 2]},${m.capas[it * 2 + 1]}]" }
            """{"x":${m.ox},"z":${m.oz},"escala":${m.escala},"v":$v,"nv":${m.nVertices},"i":$i,"ni":${m.nIndices},"capas":[$capas],"min":[${m.min.joinToString(",")}],"max":[${m.max.joinToString(",")}]}"""
        }
        donde = mapas.map { q -> o.also { trozos.add(q); o += q.size } }
        bloque = trozos.fold(ByteArray(0)) { a, t -> a + t }
    }

    /** `cifrar` de p3d.mjs: cada número como diferencia con el anterior, por columnas. */
    private fun cifrar(m: MallaLista): ByteArray {
        val nv = m.nVertices; val ni = m.nIndices; val s = ByteArray(nv * BYTES_VERTICE + par(ni * 2)); var o = 0
        fun corto(b: ByteArray, p: Int) = (b[p].toInt() and 255) or ((b[p + 1].toInt() and 255) shl 8)
        for (c in 0 until 6) {
            var a = 0
            for (k in 0 until nv) { val v = corto(m.vertices, m.vDesde + k * BYTES_VERTICE + c * 2); val d = (v - a).toShort().toInt(); val z = (d shl 1) xor (d shr 15); s[o + k] = z.toByte(); s[o + nv + k] = (z shr 8).toByte(); a = v }
            o += nv * 2
        }
        for (c in 12 until BYTES_VERTICE) { var a = 0; for (k in 0 until nv) { val v = m.vertices[m.vDesde + k * BYTES_VERTICE + c].toInt(); s[o + k] = (v - a).toByte(); a = v }; o += nv }
        var tope = 0
        for (k in 0 until ni) { val v = corto(m.indices, m.iDesde + k * 2); val d = tope - v; if (v >= tope) tope = v + 1; s[o + k] = d.toByte(); s[o + ni + k] = (d shr 8).toByte() }
        return s
    }

    fun encabezado(): String {
        val alto = { v: Int, c: Int, f: Int, x: Float, z: Float, k: Float -> """{"v":${donde[v]},"columnas":$c,"filas":$f,"x0":$x,"z0":$z,"k":$k}""" }
        val salon = "1,1,5,1,5,7,1,7"; val vestibulo = "5.125,1,7.5,1,7.5,5,10.125,5,10.125,1,11,1,11,7,5.125,7"; val escalera = "7.5,1,10.125,1,10.125,5,7.5,5"
        return """{"tipo":"interior","id":"escom_X","nombre":"Edificio de prueba","zonas":[$zonas],"interior":{"version":1,"campus":"escom","clave":"X","giro":0.4,
"columnas":96,"filas":64,"niveles":[
{"sala":"int_escom_X_0","piso":0,"nombre":"Planta baja","corto":"PB","y":0,"techo":3.1,"mapa":${donde[0]},"entrada":{"x":6,"z":6},
"suelos":[${alto(2, 21, 32, 7.5f, 1f, 0.02f)}],"techos":[${alto(5, 1, 10, 5f, 3.5f, 0.05f)},${alto(4, 21, 32, 7.5f, 1f, 0.05f)}],"altos":[${alto(6, 12, 6, 2f, 5f, 0.05f)}]},
{"sala":"int_escom_X_1","piso":1,"nombre":"Primer piso","corto":"P1","y":3.4,"techo":6.5,"mapa":${donde[1]},"entrada":{"x":9.5,"z":5.8,"rumbo":3.1416},"suelos":[${alto(3, 21, 32, 7.5f, 1f, 0.02f)}]}],
"celdas":[{"nivel":0,"n":"salon","p":[$salon],"ve":[1]},{"nivel":0,"n":"vestibulo","p":[$vestibulo],"ve":[0,2,6]},{"nivel":0,"n":"escalera","p":[$escalera],"ve":[1,3]},
{"nivel":1,"n":"escalera","p":[$escalera],"ve":[2,4]},{"nivel":1,"n":"vestibulo","p":[$vestibulo],"ve":[2,3,5]},{"nivel":1,"n":"salon","p":[$salon],"ve":[4]},{"nivel":0,"n":"exterior"}],
"partes":[{"nivel":0,"celda":0},{"nivel":0,"celda":1},{"nivel":0,"hasta":1,"celda":2},{"nivel":1,"celda":4},{"nivel":1,"celda":5},{"nivel":0,"hasta":1,"celda":6,"tipo":"fondo"}],
"puertas":[{"id":"calle","nivel":0,"x":6,"z":7,"rumbo":0,"ancho":1.4,"llegada":{"x":6,"z":6}}],
"puentes":[{"id":"P1","nivel":1,"x":11,"z":6,"rumbo":-1.5708,"llegada":{"x":10,"z":6,"rumbo":-1.5708},"hacia":"escom_Y","par":"P1"}],
"escaleras":[{"id":"U1","tipo":"u","de":0,"a":1,"cambio":[8.8125,2.25,8.8125,1],"caja":[7.5,1,10.125,5]}],
"lugares":[{"nivel":0,"tipo":"aula","letrero":"Salón 2009","p":[$salon]},{"nivel":1,"tipo":"aula","letrero":"Salón 2109","p":[$salon],"inventado":true}],
"lamparas":[{"nivel":0,"x":3,"y":3,"z":4}],"gente":[{"nivel":0,"x":2.5,"z":6.2,"rumbo":0,"pose":"sentado","asiento":0.45},{"nivel":1,"x":6,"z":3,"rumbo":1.5}],
"muebles":[{"nivel":1,"m":"mesa","x":2.75,"z":5.375,"registrable":true}]}}"""
    }

    fun bytes(encabezado: String = encabezado()): ByteArray {
        val j = encabezado.encodeToByteArray(); val s = ByteArray(8 + par(j.size) + bloque.size + PaqueteInterior.BYTES_CIERRE) { 32 }
        fun entero(o: Int, v: Int) { for (k in 0..3) s[o + k] = (v shr (k * 8)).toByte() }
        "P3D2".encodeToByteArray().copyInto(s); entero(4, par(j.size)); j.copyInto(s, 8); bloque.copyInto(s, 8 + par(j.size))
        val fin = s.size - PaqueteInterior.BYTES_CIERRE
        "FIN1".encodeToByteArray().copyInto(s, fin); entero(fin + 4, PaqueteInterior.suma(s, fin))
        return s
    }
}
