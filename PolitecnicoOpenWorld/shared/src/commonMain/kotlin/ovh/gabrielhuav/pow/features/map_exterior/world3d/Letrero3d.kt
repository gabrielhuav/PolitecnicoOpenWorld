package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Qué nombre se enseña arriba a la izquierda. Al cruzar de una calle a otra conserva el último un momento para no parpadear,
 * pero nunca lo arrastra: lejos de donde se leyó, o pasado ese momento, dice la colonia.
 */
class Letrero3d {
    var texto = ""
        private set
    private var leido = ""
    private var x = 0f; private var z = 0f; private var cuando = 0L

    /**
     * [nombre] = lo que hay en (px, pz) según [Mundo3d.lugar]; [colonia] = lo que se dice donde no hay nada con nombre.
     * Devuelve `true` si se llegó a un lugar distinto del último que tenía nombre propio.
     */
    fun poner(nombre: String?, colonia: String?, px: Float, pz: Float, ahora: Long): Boolean {
        if (nombre != null) {
            val otro = leido.isNotEmpty() && nombre != leido
            texto = nombre; leido = nombre; x = px; z = pz; cuando = ahora
            return otro
        }
        val dx = px - x; val dz = pz - z
        if (texto == leido && ahora - cuando < CONSERVA_MS && dx * dx + dz * dz < CONSERVA_METROS * CONSERVA_METROS) return false
        texto = colonia.orEmpty()
        return false
    }

    private companion object {
        const val CONSERVA_MS = 3_000L
        const val CONSERVA_METROS = 60f
    }
}

/**
 * Colonias alrededor de los dos campus. De cada una se sabe su centro, no su contorno: se dice la del centro más cercano, así
 * que junto al límite entre dos puede decir la vecina. Datos © colaboradores de OpenStreetMap (ODbL).
 */
object Colonias3d {
    private class Colonia(val nombre: String, val lat: Double, val lon: Double)

    /** Más lejos que esto de todas, mejor no decir nada. */
    private const val ALCANCE = 800.0

    fun cerca(lat: Double, lon: Double): String? {
        var mejor: Colonia? = null; var d2 = ALCANCE * ALCANCE
        for (c in TODAS) {
            val dz = (c.lat - lat) * METROS_POR_GRADO; val dx = (c.lon - lon) * METROS_POR_GRADO * COS
            val d = dx * dx + dz * dz
            if (d < d2) { mejor = c; d2 = d }
        }
        return mejor?.nombre
    }

    /** Coseno de la latitud de la zona: todas están a menos de 3 km una de otra de norte a sur. */
    private val COS = cos(19.5 * kotlin.math.PI / 180.0)

    private val TODAS = listOf(
        // Alrededor de la UAM Azcapotzalco
        Colonia("Col. Santa Catarina", 19.49176, -99.17547),
        Colonia("Col. Santa Bárbara", 19.4996, -99.17889),
        Colonia("Col. Ferrería", 19.50483, -99.17553),
        Colonia("Col. Industrial Vallejo", 19.49787, -99.16389),
        Colonia("Col. Nueva España", 19.49774, -99.18733),
        Colonia("Col. San Pablo Xalpa", 19.50519, -99.18619),
        Colonia("U.H. San Pablo Xalpa", 19.50738, -99.1866),
        Colonia("Col. Nueva Ampliación El Rosario", 19.50196, -99.18671),
        Colonia("Col. Nueva El Rosario", 19.50106, -99.18923),
        Colonia("Col. Culturas Universales", 19.50504, -99.19187),
        Colonia("Col. Xochináhuac", 19.50796, -99.19423),
        Colonia("Pueblo San Martín Xochináhuac", 19.49881, -99.19219),
        Colonia("Col. Santa Inés", 19.49498, -99.19089),
        Colonia("Col. Pasteros", 19.49526, -99.19566),
        Colonia("Col. Las Trancas", 19.49116, -99.19744),
        Colonia("Col. Presidente Madero", 19.49588, -99.20184),
        Colonia("U.H. Miguel Hidalgo", 19.49372, -99.19882),
        Colonia("U.H. Francisco Villa", 19.49801, -99.20475),
        Colonia("Col. Azcapotzalco 2000", 19.49678, -99.20557),
        Colonia("Col. Prados del Rosario", 19.50437, -99.20749),
        Colonia("Col. El Rosario", 19.50769, -99.20007),
        Colonia("Col. El Rosario", 19.50817, -99.20317),
        Colonia("Col. El Rosario", 19.51146, -99.20077),
        Colonia("Col. Hipódromo Textil", 19.51088, -99.19582),
        Colonia("Col. El Rosario", 19.51133, -99.19446),
        Colonia("Col. Manuel Rivera Anaya", 19.51024, -99.19327),
        Colonia("U.H. Novedades Impacto", 19.50862, -99.19056),
        Colonia("Barrio San Andrés", 19.49211, -99.18027),
        Colonia("Barrio de Santa Bárbara", 19.49513, -99.18025),
        Colonia("Pueblo San Andrés Tetlanman", 19.49335, -99.18246),
        Colonia("Col. Tezozómoc", 19.48936, -99.19816),
        Colonia("Col. San Juan Tlihuaca", 19.48944, -99.20461),
        Colonia("Col. San Marcos", 19.48842, -99.18266),
        Colonia("Col. Nuevo San Rafael", 19.48895, -99.18752),
        Colonia("Col. Santo Domingo", 19.48864, -99.1915),
        Colonia("Col. Las Salinas", 19.48751, -99.16474),
        // Alrededor de la ESCOM
        Colonia("Col. San Bartolo Atepehuacan", 19.49359, -99.14337),
        Colonia("Col. Planetario Lindavista", 19.49538, -99.14175),
        Colonia("U.H. Lindavista Vallejo", 19.49234, -99.14773),
        Colonia("U.H. Lindavista Vallejo", 19.50102, -99.15457),
        Colonia("U.H. Lindavista Vallejo", 19.49671, -99.14955),
        Colonia("Col. Nueva Industrial Vallejo", 19.49527, -99.1537),
        Colonia("Col. Vallejo La Patera", 19.50496, -99.15367),
        Colonia("Col. Nueva Industrial Vallejo", 19.50752, -99.15291),
        Colonia("Col. Nueva Industrial Vallejo", 19.51299, -99.15227),
        Colonia("Torres Lindavista", 19.50988, -99.14581),
        Colonia("Residencial La Salle", 19.51334, -99.14236),
        Colonia("Col. Jardines del Mediterráneo", 19.51124, -99.14204),
        Colonia("Col. Jardines del Mediterráneo", 19.51565, -99.14287),
        Colonia("U.P. Adolfo López Mateos", 19.50027, -99.13729),
        Colonia("Col. Sierravista", 19.50752, -99.13645),
        Colonia("Col. La Escalera", 19.51132, -99.13465),
        Colonia("Col. San José Ticomán", 19.50591, -99.13312),
        Colonia("Col. Zacatenco", 19.50459, -99.13159),
        Colonia("Col. Juan de Dios Bátiz", 19.50368, -99.12948),
        Colonia("Col. Lindavista", 19.49258, -99.12926),
        Colonia("Col. Ticomán", 19.51638, -99.13607),
        Colonia("Col. Ticomán", 19.51446, -99.13612),
        Colonia("Col. La Purísima Ticomán", 19.51587, -99.13946),
        Colonia("Col. Santa María Ticomán", 19.51541, -99.13189),
        Colonia("Col. San Andrés de las Salinas", 19.4901, -99.15365),
        Colonia("Col. Valle del Tepeyac", 19.48811, -99.14162),
    )
}

/** Distancia de (x, z) a la orilla de una calle; negativa = encima de ella. */
internal fun metrosALaOrilla(c: Calle3d, x: Float, z: Float): Float {
    var d2 = Float.MAX_VALUE
    for (i in 0 until c.nPuntos - 1) d2 = minOf(d2, distancia2Segmento(x, z, c.p[i * 2], c.p[i * 2 + 1], c.p[i * 2 + 2], c.p[i * 2 + 3]))
    return sqrt(d2) - c.mitad
}
