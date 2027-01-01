package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** La cámara, en coche y a pie, entre los edificios, postes y barandales de verdad de los dos campus. */
class CamaraCampusTest {
    private val carpeta = File("src/main/assets")

    @Test fun en_la_uam_no_se_pega_al_coche() = recorrer("uam_azc", PaqueteCalles.RUTA_UAM_AZC, true)
    @Test fun en_la_escom_no_se_pega_al_coche() = recorrer("escom", PaqueteCalles.RUTA_ESCOM, true)
    @Test fun en_la_uam_no_mira_al_piso_a_quien_camina() = recorrer("uam_azc", PaqueteCalles.RUTA_UAM_AZC, false)
    @Test fun en_la_escom_no_mira_al_piso_a_quien_camina() = recorrer("escom", PaqueteCalles.RUTA_ESCOM, false)

    private fun recorrer(nombre: String, ruta: String, coche: Boolean) {
        val archivo = File(carpeta, "WORLD3D/$nombre.p3d"); assumeTrue(archivo.exists())
        val campus = PaqueteP3d.leer(archivo.readBytes())!!
        val calles = PaqueteCalles.leer(File(carpeta, ruta).readText())!!
        val proy = Proyeccion3d(campus.cabecera.lat0, campus.cabecera.lon0); val puesto = CampusPuesto(campus, 0f, 0f)
        val red = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, 0f, 0f, calles.datos)
        // Van todos los edificios del mapa: los de dentro del campus no se dibujan y `Mundo3d` no debe contarlos como paredes.
        val huellas = calles.huellas(proy)
        val plan = CiudadPlan(red, huellas, listOf(puesto.perimetro), puesto.puertas).also(puesto::registrarEn)
        val mundo = Mundo3d(proy, listOf(puesto), plan) { null }
        val solidos = campus.cabecera.colisiones.filter { it.p.size >= 6 }.map { k -> FloatArray(k.p.size) { k.p[it] } to k.h }
        val limites = solidos.map { CiudadPlan.limites(it.first) }
        fun cercaDe(x: Float, z: Float, m: Float) = solidos.indices.any { i ->
            val l = limites[i]
            x > l[0] - m && x < l[2] + m && z > l[1] - m && z < l[3] + m
        }
        // Grueso de verdad, aunque esté girado: su área entre lo más largo que mide.
        val grueso = solidos.map { (q, _) ->
            var area = 0f; var largo = 0.01f
            for (i in 0 until q.size / 2) {
                val j = (i + 1) % (q.size / 2)
                area += q[i * 2] * q[j * 2 + 1] - q[j * 2] * q[i * 2 + 1]
                for (k in 0 until i) largo = maxOf(largo, hypot(q[k * 2] - q[i * 2], q[k * 2 + 1] - q[i * 2 + 1]))
            }
            abs(area) / 2f / largo
        }

        // Una casa de un piso tapa la vista hasta donde se dibuja su pretil, no solo hasta su techo.
        val casa = plan.todosLosLotes().first { it.uso == UsoLote.CASA && it.pisos == 1 }
        fun pasaPorEncima(y: Float) = mundo.libre(casa.cx + casa.nx * 0.1f, y, casa.cz + casa.nz * 0.1f, casa.cx - casa.nx * 0.5f, y, casa.cz - casa.nz * 0.5f) >= 1f
        assertEquals("el pretil no estorba", false, pasaPorEncima(casa.alto + 1f))
        assertEquals("el cielo estorba", true, pasaPorEncima(casa.alto + 1.6f))

        val r = Azar(41); val p = puesto.perimetro; val caja = CiudadPlan.limites(p)
        var vistos = 0; var pegada = 0; var encima = 0; var dentro = 0; var rayos = 0L
        while (vistos < 1500) {
            val x = caja[0] + r.f() * (caja[2] - caja[0]); val z = caja[1] + r.f() * (caja[3] - caja[1])
            // El coche no cabe a menos de un metro de un sólido.
            if (!dentroPoligono(p, x, z) || cercaDe(x, z, if (coche) 1f else 0.3f)) continue
            vistos++
            val o = Seguido3d().apply { conduciendo = coche; alto = if (coche) 1.45f else 1.75f; this.x = x; this.z = z; y = mundo.suelo(x, z); rumbo = r.f() * 6.28f }
            val c = Camara3d().also { it.mirarA(o.rumbo) }
            // Avanza dando vuelta para barrer los estorbos.
            for (i in 0 until 20) {
                o.rumbo += 0.05f; c.mirarA(o.rumbo)
                c.actualizar(1f / 30f, o, 2f) { ax, ay, az, bx, by, bz -> rayos++; mundo.libre(ax, ay, az, bx, by, bz) }
                val dx = c.x - o.x; val dy = c.y - o.y - if (coche) 1.35f else 1.52f; val dz = c.z - o.z
                // A pie sí se pega si hay una pared a la espalda, pero nunca clava la vista en el piso ni se queda a ras de él.
                if (if (coche) sqrt(dx * dx + dy * dy + dz * dz) < Camara3d.MINIMO_COCHE else c.pitch < Camara3d.INCLINACION_A_PIE || c.y - o.y !in 1.4f..3.6f) pegada++
                if (c.encima) encima++
                // Un poste no es un edificio: solo cuenta lo que mide más de un metro y pico de grueso.
                if (solidos.indices.any { k -> grueso[k] > 1.2f && solidos[k].second > c.y && dentroPoligono(solidos[k].first, c.x, c.z) }) dentro++
            }
        }
        println("$nombre ${if (coche) "en coche" else "a pie"}: ${vistos * 20} cuadros, pegada $pegada, encima $encima, dentro $dentro, ${rayos / (vistos * 20)} rayos por cuadro")
        assertEquals("se pegó", 0, pegada)
        assertEquals("entró a un edificio", 0, dentro)
        assertTrue("casi no se ve al jugador: $encima", encima < vistos * 20 * 0.02f)
    }
}
