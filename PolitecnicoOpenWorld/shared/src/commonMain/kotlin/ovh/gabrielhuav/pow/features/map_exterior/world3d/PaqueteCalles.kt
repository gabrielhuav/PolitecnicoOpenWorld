package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlinx.serialization.Serializable
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.domain.models.map.MapNode
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.platform.assets.PowAssets

// Calles y edificios reales de una zona, dentro de la app (tools/mundo3d/empaquetar_calles.mjs). Con esto el campus
// inicial se juega sin internet y las calles tienen nombre. Datos © colaboradores de OpenStreetMap (ODbL).

@Serializable
data class ArchivoCalles(
    val v: Int = 1,
    val nombre: String = "",
    val lat0: Double = 0.0, val lon0: Double = 0.0,
    /** sur, oeste, norte, este */
    val caja: List<Double> = emptyList(),
    val clases: List<String> = emptyList(),
    val nombres: List<String> = emptyList(),
    /** id, clase, nombre, banderas (1 autos, 2 gente), x0, z0, dx, dz… en decímetros. */
    val calles: List<List<Long>> = emptyList(),
    /** id, clase, alto en decímetros, nombre, x0, z0, dx, dz… */
    val huellas: List<List<Long>> = emptyList(),
)

class PaqueteCalles(private val a: ArchivoCalles) {
    private val proy = Proyeccion3d(a.lat0, a.lon0)

    /** Red para el resto del juego (tráfico, peatones, policía, rutas): la misma forma que la que llega de internet. */
    val red: List<MapWay> by lazy {
        a.calles.mapNotNull { c ->
            if (c.size < 8) return@mapNotNull null
            val p = metros(c)
            // El id del nodo sale de su posición: dos calles que se tocan comparten nodo, y así se arma el grafo de rutas.
            val nodos = List(p.size / 2) { MapNode(idNodo(p[it * 2], p[it * 2 + 1]), proy.lat(p[it * 2 + 1]), proy.lon(p[it * 2])) }
            MapWay(c[0], nodos, isForCars = c[3] and 1L != 0L, isForPeople = c[3] and 2L != 0L)
        }
    }

    val datos: Map<Long, DatosCalle> by lazy {
        a.calles.associate { it[0] to DatosCalle(a.nombres.getOrNull(it[2].toInt())?.takeIf(String::isNotBlank), a.clases.getOrElse(it[1].toInt()) { "" }) }
    }

    /** Huellas en metros del mundo [destino]. */
    fun huellas(destino: Proyeccion3d): List<Huella3d> = a.huellas.mapNotNull { h ->
        if (h.size < 10) return@mapNotNull null
        val p = metros(h)
        for (i in p.indices step 2) { val la = proy.lat(p[i + 1]); val lo = proy.lon(p[i]); p[i] = destino.x(lo); p[i + 1] = destino.z(la) }
        Huella3d(h[0], p, h[2] / 10f, ClaseHuella.entries.getOrElse(h[1].toInt()) { ClaseHuella.PARQUE }, a.nombres.getOrElse(h[3].toInt()) { "" })
    }

    /** ¿La zona empaquetada queda a menos de [radio] metros del punto? */
    fun toca(lat: Double, lon: Double, radio: Double): Boolean = cubre(lat, lon, -radio)

    /** ¿El punto está dentro de la zona empaquetada, a más de [margen] metros de la orilla? */
    fun cubre(lat: Double, lon: Double, margen: Double): Boolean {
        if (a.caja.size < 4) return false
        val g = margen / METROS_POR_GRADO
        return lat > a.caja[0] + g && lat < a.caja[2] - g && lon > a.caja[1] + g && lon < a.caja[3] - g
    }

    private fun metros(c: List<Long>): FloatArray {
        val s = FloatArray((c.size - 4) / 2 * 2)
        var x = 0L; var z = 0L
        for (i in s.indices step 2) { x += c[4 + i]; z += c[5 + i]; s[i] = x / 10f; s[i + 1] = z / 10f }
        return s
    }

    companion object {
        const val RUTA_UAM_AZC = "WORLD3D/calles_uam_azc.json"
        const val RUTA_ESCOM = "WORLD3D/calles_escom.json"
        /** Más cerca de la orilla del paquete que esto se prefieren las calles de internet, que siguen del otro lado. */
        const val MARGEN = 250.0

        /** Zonas incluidas en la app. Pesan poco y se leen aparte: el tráfico las usa sin tener que cargar el motor 3D. */
        val incluidos: List<PaqueteCalles> by lazy {
            listOf(RUTA_UAM_AZC, RUTA_ESCOM).filter { PowAssets.existe(it) }.mapNotNull { leer(PowAssets.texto(it)) }
        }

        /** El paquete que cubre este punto, si lo hay. La primera vez lee del disco: segundo plano. */
        fun en(lat: Double, lon: Double): PaqueteCalles? = incluidos.firstOrNull { it.cubre(lat, lon, MARGEN) }

        /** Nombre y ancho de todas las calles incluidas, por id de OSM: sirven también para las que llegan de internet. */
        val datosIncluidos: Map<Long, DatosCalle> by lazy { incluidos.fold(HashMap()) { m, p -> m.putAll(p.datos); m } }

        private fun idNodo(x: Float, z: Float): Long = 9_000_000_000L + ((x * 2f).toLong() + 40_000L) * 100_000L + ((z * 2f).toLong() + 40_000L)

        fun leer(json: String): PaqueteCalles? = try {
            PaqueteCalles(PowJson.decodeFromString(ArchivoCalles.serializer(), json))
        } catch (e: IllegalArgumentException) {
            null // archivo dañado: el juego sigue con las calles de internet
        }
    }
}
