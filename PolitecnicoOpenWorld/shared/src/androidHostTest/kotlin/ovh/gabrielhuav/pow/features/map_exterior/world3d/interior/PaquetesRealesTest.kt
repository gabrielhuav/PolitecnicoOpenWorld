package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Las mismas reglas de los edificios inventados, en los paquetes de verdad que trae el juego. Sin paquetes no hay nada que revisar. */
class PaquetesRealesTest {
    private val paquetes: List<PaqueteInterior> = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, "app/src/main/assets/WORLD3D/interiores") }.firstOrNull { it.isDirectory }
        ?.listFiles { f -> f.name.endsWith(".p3d") && f.name != "muebles.p3d" }.orEmpty().sortedBy { it.name }.map { f ->
            when (val l = PaqueteInterior.leer(f.readBytes())) { is LecturaInterior.Listo -> l.paquete; is LecturaInterior.Rechazado -> error("${f.name}: ${l.motivo}") }
        }

    @Test
    fun la_camara_nunca_se_mete_en_un_muro_ni_pasa_el_techo() {
        for (p in paquetes) {
            val r = Random(p.id.hashCode()); val malas = ArrayList<String>(); var cuadros = 0; var tapados = 0
            repeat(40) {
                var n: Int; var x: Float; var z: Float
                do { n = r.nextInt(p.nNiveles); x = r.nextFloat() * p.ancho; z = r.nextFloat() * p.fondo } while (p.bloquea(n, x, z))
                try {
                    val q = Paseo(p, n, x, z, r.nextFloat() * 6.28f); var rumbo = r.nextFloat() * 6.28f; var giro = 0f; var cabeceo = 0f
                    repeat(300) { i ->
                        if (i % 45 == 0) { giro = (r.nextFloat() - 0.5f) * 0.12f; cabeceo = (r.nextFloat() - 0.5f) * 0.06f }
                        q.camara.girar(giro, cabeceo)
                        if (!q.paso(sin(rumbo) * 3f / 60f, -cos(rumbo) * 3f / 60f)) rumbo = r.nextFloat() * 6.28f
                    }
                    cuadros += q.cuadros; tapados += q.tapados
                } catch (e: AssertionError) { malas.add(e.message.orEmpty()) }
            }
            assertTrue(malas.isEmpty(), "${p.id}: ${malas.size} de 40 paseos fallan: ${malas.take(6).joinToString("\n")}")
            assertTrue(tapados <= cuadros / 50, "${p.id}: no se ve al jugador en $tapados de $cuadros cuadros")
        }
    }

    /** Busca un camino por los cuadros libres de un lado al otro de cada escalera y lo recorre de ida y vuelta. */
    @Test
    fun en_la_linea_de_cada_escalera_los_dos_pisos_miden_lo_mismo_y_se_cabe() {
        for (p in paquetes) for (e in p.escaleras) {
            val c = e.cambio; val largo = hypot(c[2] - c[0], c[3] - c[1]); val nx = -(c[3] - c[1]) / largo; val nz = (c[2] - c[0]) / largo; var pasa = 0
            for (k in 1..19) {
                val f = k / 20f; val x = c[0] + (c[2] - c[0]) * f; val z = c[1] + (c[3] - c[1]) * f; val s = 0.03f
                if (p.bloquea(e.de, x - nx * s, z - nz * s) || p.bloquea(e.a, x + nx * s, z + nz * s)) continue
                val a = p.suelo(e.de, x - nx * s, z - nz * s); val b = p.suelo(e.a, x + nx * s, z + nz * s)
                assertTrue(abs(a - b) < 0.18f, "${p.id} ${e.id}: al cruzar en ($x, $z) pasa de $a a $b"); assertTrue(Nivel3d.cruzar(p, e.de, x - nx * s, z - nz * s, x + nx * s, z + nz * s) == e.a); pasa++
            }
            assertTrue(pasa * largo / 20f >= 0.5f, "${p.id} ${e.id}: por la línea solo se cabe en ${pasa * largo / 20f} m")
        }
    }

    @Test
    fun la_gente_y_las_llegadas_caben_y_la_escena_arranca() {
        for (p in paquetes) {
            val s = EscenaSala3d(p); val e = EntradaSala3d(); val d = p.datos
            for ((i, n) in d.niveles.withIndex()) {
                assertTrue(Nivel3d.libreCerca(p, i, n.entrada.x, n.entrada.z, 1f) != null, "${n.sala}: no se cabe en la entrada")
                e.nivel = i; e.x = n.entrada.x; e.z = n.entrada.z; s.aparecer(i, e.x, e.z, n.entrada.rumbo); repeat(20) { s.actualizar(e, 1f / 60f, 2f, Calidad3d.BAJA) }
                assertTrue(s.nivel == i && s.letrero.isNotEmpty() && p.piezas.any { p.seDibuja(s.mirada, it) }, "${n.sala}: no se dibuja nada en la entrada")
            }
            for (q in d.puertas) assertTrue(!p.bloquea(q.nivel, q.llegada.x, q.llegada.z), "${p.id} ${q.id}: la llegada está bloqueada")
        }
    }

    /** Desde donde esté el jugador, ninguna celda a la que llega la vista puede faltar en lo que se dibuja. */
    @Test
    fun nunca_falta_una_celda_que_se_ve() {
        for (p in paquetes) {
            val s = EscenaSala3d(p); val o = ObstaculosSala(p); val r = Random(5); val e = EntradaSala3d(); val faltan = HashMap<String, Int>(); var rayos = 0
            repeat(300) {
                var n: Int; var x: Float; var z: Float
                do { n = r.nextInt(p.nNiveles); x = r.nextFloat() * p.ancho; z = r.nextFloat() * p.fondo } while (p.bloquea(n, x, z))
                s.aparecer(n, x, z, r.nextFloat() * 6.28f); e.nivel = n; e.x = x; e.z = z; repeat(5) { s.actualizar(e, 1f / 60f, 2f, Calidad3d.BAJA) }
                val m = s.mirada
                repeat(40) {
                    val a = r.nextFloat() * 6.28f; val dx = 40f * sin(a); val dz = 40f * cos(a); val dy = (r.nextFloat() - 0.5f) * 8f
                    o.nivel = s.camara.nivel; val f = o.libre(m.x, m.y, m.z, m.x + dx, m.y + dy, m.z + dz); var q = o.nivel; var ax = m.x; var az = m.z
                    for (k in 1..80) {
                        val g = f * k / 80f * 0.998f; val bx = m.x + dx * g; val bz = m.z + dz * g; q = Nivel3d.cruzar(p, q, ax, az, bx, bz); ax = bx; az = bz
                        val c = p.celdaEn(q, ax, az); rayos++
                        if (p.datos.celdas[c].lejos(ax, az) == 0f && !p.seVe(m.celda, c) && !p.seVe(m.celdaCamara, c)) { val t = "${p.datos.celdas[m.celda].n} -> ${p.datos.celdas[c].n}"; faltan[t] = (faltan[t] ?: 0) + 1 }
                    }
                }
            }
            assertTrue(faltan.isEmpty(), "${p.id}: se ven y no se dibujan, de $rayos puntos: ${faltan.entries.sortedByDescending { it.value }.take(12)}")
        }
    }
}
