package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.ai.Cajon3d
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprint
import ovh.gabrielhuav.pow.domain.models.map.CollisionPolygon
import ovh.gabrielhuav.pow.domain.models.map.CollisionWall
import ovh.gabrielhuav.pow.domain.models.map.FootprintKind
import ovh.gabrielhuav.pow.domain.models.map.GeoNode
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Nombre y clase de una calle: datos que `MapWay` no trae y que solo existen en las zonas empaquetadas. */
class DatosCalle(val nombre: String?, val clase: String)

/** Campus horneado colocado en el mundo; (dx, dz) lleva sus metros a los del origen actual. */
class CampusPuesto(val paquete: PaqueteP3d, val dx: Float, val dz: Float) {
    val perimetro: FloatArray = paquete.cabecera.perimetro.let { p -> FloatArray(p.size) { p[it] + if (it % 2 == 0) dx else dz } }
    /** Puertas por las que entra la gente a pie. */
    val puertas: List<FloatArray> = paquete.cabecera.accesos.filter { it.tipo == "peaton" }.map { floatArrayOf(it.x + dx, it.z + dz) }

    /** Suma a la ciudad los faroles y los troncos de este campus. */
    fun registrarEn(plan: CiudadPlan) {
        plan.agregarFaroles(puntos(paquete.cabecera.faroles))
        plan.agregarArboles(puntos(paquete.cabecera.arboles))
    }

    private fun puntos(l: List<List<Float>>): List<FloatArray> = l.filter { it.size >= 2 }.map { floatArrayOf(it[0] + dx, it[1] + dz) }
}

/** Entrada de un edificio de un campus. [edificio] no cambia entre partidas: de él sale siempre el mismo interior. */
class PuertaEdificio3d(val edificio: Long, val nombre: String, val lugar: GeoPoint, val ancho: Float, val fondo: Float)

/** Sólido para choques de cámara: base poligonal y altura. */
private class Prisma(val p: FloatArray, val h: Float)

/**
 * El mundo alrededor de un origen: campus horneados + ciudad generada desde las calles. Es inmutable: cuando cambia la red
 * de calles o el jugador se va lejos se arma otro en segundo plano y se cambia entero.
 */
class Mundo3d(
    val proy: Proyeccion3d,
    val campus: List<CampusPuesto>,
    val plan: CiudadPlan,
    private val kit: (String) -> Modelo3d?,
) {
    /** Edificios reales y de los campus; las casas generadas se consultan directo en el plano. */
    private val solidos = MapaCeldas<ArrayList<Prisma>>(1024)

    init {
        for (h in plan.huellas) {
            if (h.clase != ClaseHuella.EDIFICIO && h.clase != ClaseHuella.ESCUELA) continue
            val l = CiudadPlan.limites(h.p)
            // El mapa también trae los edificios de dentro de un campus: ahí no se dibujan, así que tampoco tapan la vista.
            if (!plan.excluido((l[0] + l[2]) / 2f, (l[1] + l[3]) / 2f)) agregarSolido(h.p, h.alto + Camara3d.PRETIL)
        }
        for (c in campus) for (k in c.paquete.cabecera.colisiones) {
            if (k.p.size >= 6) agregarSolido(FloatArray(k.p.size) { k.p[it] + if (it % 2 == 0) c.dx else c.dz }, k.h)
        }
    }

    private fun agregarSolido(p: FloatArray, h: Float) {
        val l = CiudadPlan.limites(p); val s = Prisma(p, h)
        for (i in celda(l[0])..celda(l[2])) for (j in celda(l[1])..celda(l[3])) solidos.obtener(RejillaCalles.clave(i, j)) { ArrayList(4) }.add(s)
    }

    private fun celda(v: Float): Int = floor(v / CELDA).toInt()

    /** Malla de una zona de ciudad (segundo plano). */
    fun zonaCiudad(ix: Int, iz: Int): MallaLista = CiudadMallas(plan, kit).construir(ix, iz)

    /** Hasta dónde se dibuja un lote: más arriba que su [Lote.alto], por la banqueta y el pretil. Una barda no lleva pretil. */
    private fun altoVisto(l: Lote): Float = l.alto + if (l.uso == UsoLote.BARDA) 0.5f else Camara3d.PRETIL

    /** [libre] para la cámara, hecho una sola vez: `mundo::libre` crearía un objeto en cada cuadro. */
    val estorbos = object : Obstaculos3d {
        override fun libre(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float) = this@Mundo3d.libre(ax, ay, az, bx, by, bz)
        override fun vista(ax: Float, az: Float, bx: Float, bz: Float) = plan.bultos.vista(ax, az, bx, bz)
    }

    /** Fracción libre (0..1) del segmento a-b antes de tocar un edificio: para que la cámara no atraviese paredes. */
    fun libre(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float {
        var m = 1f
        for (i in celda(min(ax, bx))..celda(max(ax, bx))) for (j in celda(min(az, bz))..celda(max(az, bz))) {
            solidos[RejillaCalles.clave(i, j)]?.let { l -> for (k in l.indices) m = pared(l[k].p, l[k].h, ax, ay, az, bx, by, bz, m) }
            plan.lotesEn(i, j)?.let { l -> for (k in l.indices) m = pared(l[k].esquinas, altoVisto(l[k]), ax, ay, az, bx, by, bz, m) }
        }
        return m
    }

    private fun pared(p: FloatArray, h: Float, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, hasta: Float): Float {
        var m = hasta
        val n = p.size / 2
        var k = n - 1
        for (q in 0 until n) {
            val t = corte(ax, az, bx, bz, p[k * 2], p[k * 2 + 1], p[q * 2], p[q * 2 + 1])
            if (t < m && ay + (by - ay) * t < h) m = t
            k = q
        }
        return m
    }

    /** Fracción del segmento a-b donde cruza al segmento c-d; 2 si no se tocan. */
    private fun corte(ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float, dx: Float, dz: Float): Float {
        val rx = bx - ax; val rz = bz - az; val sx = dx - cx; val sz = dz - cz
        val den = rx * sz - rz * sx
        if (abs(den) < 1e-6f) return 2f
        val t = ((cx - ax) * sz - (cz - az) * sx) / den
        val u = ((cx - ax) * rz - (cz - az) * rx) / den
        return if (t in 0f..1f && u in 0f..1f) t else 2f
    }

    /** ¿Un paso a pie de [a] a [b] topa con un poste, un árbol o un puesto? */
    fun topaPie(a: GeoPoint, b: GeoPoint): Boolean =
        plan.bultos.topa(proy.x(a.longitude), proy.z(a.latitude), proy.x(b.longitude), proy.z(b.latitude), RADIO_JUGADOR)

    /** Lo mismo para un coche de [ancho] × [largo] metros con el rumbo dado en grados. */
    fun topaCoche(a: GeoPoint, b: GeoPoint, grados: Float, ancho: Double, largo: Double): Boolean = plan.bultos.topaCoche(
        proy.x(a.longitude), proy.z(a.latitude), proy.x(b.longitude), proy.z(b.latitude),
        grados * (kotlin.math.PI / 180.0).toFloat(), ancho.toFloat() / 2f, largo.toFloat() / 2f,
    )

    /** Altura del suelo que se pisa. */
    fun suelo(x: Float, z: Float): Float {
        for (c in campus) if (dentroPoligono(c.perimetro, x, z)) return c.paquete.alturaEn(x - c.dx, z - c.dz) ?: CiudadPlan.ALTO_ACERA
        return if (plan.rejilla.borde(x, z) < 0f) 0.02f else CiudadPlan.ALTO_ACERA
    }

    /** Cajones de estacionamiento de los campus. En el paquete yaw 0 = sur; `rotationAngle` va 90° atrás del rumbo de brújula. */
    val cajones: List<Cajon3d> = campus.flatMap { c ->
        c.paquete.cabecera.cajones.map { Cajon3d(GeoPoint(proy.lat(it.z + c.dz), proy.lon(it.x + c.dx)), (450f - it.yaw) % 360f) }
    }

    /** Edificios de los campus a los que se puede entrar. */
    val puertas: List<PuertaEdificio3d> = campus.flatMap { c ->
        val cab = c.paquete.cabecera
        cab.puertas.map { p ->
            PuertaEdificio3d(semilla(cab.id + p.n), p.n, GeoPoint(proy.lat(p.z + c.dz), proy.lon(p.x + c.dx)), p.ancho, p.fondo)
        }
    }

    /** Calles del mapa que corren por dentro de un campus: ahí se dibuja el campus y no el asfalto, así que ningún coche las usa. */
    val callesDeCampus: Set<Long> by lazy {
        val q = FloatArray(4)
        plan.calles.filter { c ->
            val n = max(2, (c.total / 4f).toInt()); var dentro = 0
            for (i in 0 until n) { c.en((i + 0.5f) * c.total / n, q); if (enCampus(q[0], q[1]) != null) dentro++ }
            dentro > n * 0.2f
        }.mapTo(HashSet()) { it.id }
    }

    /** ¿Este punto quedó dentro de una casa del mundo 3D? Solo cuentan las de la ciudad: a los edificios de los campus se entra por su puerta. */
    fun dentroDeCasa(x: Float, z: Float): Boolean {
        plan.lotesEn(celda(x), celda(z))?.let { l -> for (k in l.indices) if (dentroPoligono(l[k].esquinas, x, z)) return true }
        return plan.huellas.any { (it.clase == ClaseHuella.EDIFICIO || it.clase == ClaseHuella.ESCUELA) && dentroPoligono(it.p, x, z) && !plan.excluido(x, z) }
    }

    /**
     * La banqueta ([enCoche]: el arroyo) más cercana y libre para quien quedó dentro de una casa: en el mapa plano, o en una partida de antes,
     * ahí no había nada. `null` si no está dentro o no hay a dónde.
     */
    fun afuera(x: Float, z: Float, enCoche: Boolean = false): FloatArray? {
        if (!dentroDeCasa(x, z)) return null
        // Hay manzanas de naves con casas a casi 100 m de la calle más cercana.
        for (r in 1..140) for (k in 0 until 24) {
            val a = k * (kotlin.math.PI / 12).toFloat(); val nx = x + kotlin.math.sin(a) * r; val nz = z - kotlin.math.cos(a) * r
            val orilla = plan.rejilla.borde(nx, nz)
            if (if (enCoche) orilla > -1.6f else orilla !in 0.4f..3.5f) continue
            if (dentroDeCasa(nx, nz) || enCampus(nx, nz) != null || plan.bultos.cerca(nx, nz, if (enCoche) 2.2f else 0.5f)) continue
            if ((0 until 4).all { val b = it * (kotlin.math.PI / 2).toFloat(); libre(nx, 1f, nz, nx + kotlin.math.sin(b) * HOLGADO, 1f, nz + kotlin.math.cos(b) * HOLGADO) >= 1f }) return floatArrayOf(nx, nz)
        }
        return null
    }

    fun enCampus(x: Float, z: Float): CampusPuesto? = campus.firstOrNull { dentroPoligono(it.perimetro, x, z) }

    /** Lo que tiene nombre en la ciudad, con su caja (x mínima, z mínima, x máxima, z máxima) para descartar rápido lo que queda lejos. */
    private val callesConNombre by lazy { plan.calles.filter { it.nombre != null }.map { Pair(it, CiudadPlan.limites(it.p)) } }
    private val plazasYParques: List<Triple<String, FloatArray, FloatArray>> by lazy {
        val parques = plan.huellas.filter { (it.clase == ClaseHuella.PARQUE || it.clase == ClaseHuella.CANCHA) && it.nombre.substringBefore(' ') in AREAS }.map { Pair(it.nombre, it.p) }
        // Las plazas que arma el juego no existen en el mapa: llevan el nombre de su calle.
        val plazas = plan.plazas.mapNotNull { (x, z) ->
            val piso = plan.zona(CiudadPlan.indice(x), CiudadPlan.indice(z))?.huellas?.firstOrNull { it.clase == ClaseHuella.PLAZA && dentroPoligono(it.p, x, z) }
            val calle = calleCerca(x, z, ALCANCE_PLAZA, null)
            if (piso == null || calle == null) null else Pair(nombreDePlaza(calle), piso.p)
        }
        (plazas + parques).map { (nombre, p) -> Triple(nombre, p, CiudadPlan.limites(p)) }
    }

    /**
     * Nombre de lo que hay en (x, z), para el letrero de la pantalla: un edificio o plaza del campus solo dentro de él; afuera,
     * el parque o la plaza que se pisa o la calle con nombre más cercana. `null` = nada cerca tiene nombre.
     * [antes] es lo que decía: en un crucero, donde dos calles quedan igual de cerca, se queda con la que ya estaba.
     */
    fun lugar(x: Float, z: Float, antes: String? = null): String? {
        enCampus(x, z)?.let { c ->
            var mejor: LugarP3d? = null; var d2 = Float.MAX_VALUE
            for (l in c.paquete.cabecera.lugares) {
                val dx = l.x + c.dx - x; val dz = l.z + c.dz - z; val d = dx * dx + dz * dz
                if (d < l.r * l.r * 1.3f && d < d2) { mejor = l; d2 = d }
            }
            return mejor?.n ?: c.paquete.cabecera.nombre
        }
        for ((nombre, p, l) in plazasYParques) if (x >= l[0] && z >= l[1] && x <= l[2] && z <= l[3] && dentroPoligono(p, x, z)) return nombre
        return calleCerca(x, z, ALCANCE_CALLE, antes)
    }

    private fun calleCerca(x: Float, z: Float, alcance: Float, antes: String?): String? {
        var mejor: String? = null; var d = alcance
        for ((c, l) in callesConNombre) {
            val margen = alcance + c.mitad
            if (x < l[0] - margen || z < l[1] - margen || x > l[2] + margen || z > l[3] + margen) continue
            val k = metrosALaOrilla(c, x, z) - if (c.nombre == antes) VENTAJA else 0f
            if (k < d) { mejor = c.nombre; d = k }
        }
        return mejor
    }

    /** Colisiones de las casas generadas a menos de [r] metros, en lat/lon para el ViewModel. */
    fun colisionesCiudad(x: Float, z: Float, r: Float): List<CollisionPolygon> {
        val s = plan.lotesCerca(x, z, r).mapTo(ArrayList()) { poligono(PREFIJO + it.semilla.toString(36), it.esquinas) }
        // Edificios reales de OpenStreetMap que se dibujan con su huella.
        for (h in plan.huellas) {
            if (h.clase != ClaseHuella.EDIFICIO && h.clase != ClaseHuella.ESCUELA) continue
            val l = CiudadPlan.limites(h.p)
            if (l[0] > x + r || l[2] < x - r || l[1] > z + r || l[3] < z - r || plan.excluido((l[0] + l[2]) / 2f, (l[1] + l[3]) / 2f)) continue
            s.add(poligono("${PREFIJO}H${h.id}", h.p))
        }
        return s
    }

    private fun poligono(nombre: String, p: FloatArray) = CollisionPolygon(nombre, List(p.size / 2) { GeoNode(proy.lat(p[it * 2 + 1]), proy.lon(p[it * 2])) })

    private val banquetas: Map<Long, Double> = plan.calles.associate { it.id to (it.mitad + if (it.acera > 0f) it.acera * 0.45f else 0.9f) / METROS_POR_GRADO }

    /** Grados del centro de la calle a la mitad de su banqueta: por ahí caminan los peatones. */
    fun banquetaDe(calle: Long): Double = banquetas[calle] ?: (5.1 / METROS_POR_GRADO)

    /** Edificios y bardas de los campus horneados, en lat/lon. */
    fun colisionesCampus(): Pair<List<CollisionPolygon>, List<CollisionWall>> {
        val poligonos = ArrayList<CollisionPolygon>(); val muros = ArrayList<CollisionWall>()
        campus.forEachIndexed { ci, c ->
            c.paquete.cabecera.colisiones.forEachIndexed { i, k ->
                if (k.p.size >= 6) poligonos.add(CollisionPolygon("$PREFIJO${ci}_$i", List(k.p.size / 2) { GeoNode(proy.lat(k.p[it * 2 + 1] + c.dz), proy.lon(k.p[it * 2] + c.dx)) }))
            }
            c.paquete.cabecera.muros.forEachIndexed { i, w ->
                if (w.size >= 4) muros.add(CollisionWall("${PREFIJO}M${ci}_$i", proy.lat(w[1] + c.dz), proy.lon(w[0] + c.dx), proy.lat(w[3] + c.dz), proy.lon(w[2] + c.dx)))
            }
        }
        return Pair(poligonos, muros)
    }

    companion object {
        private const val CELDA = CiudadPlan.CELDA_LOTE
        private const val RADIO_JUGADOR = 0.26f
        /** Lo que debe quedar libre alrededor de donde se saca a alguien de una casa. */
        private const val HOLGADO = 0.6f
        /** Metros desde la orilla de una calle hasta donde todavía se dice su nombre: la banqueta, los patios y media manzana. */
        private const val ALCANCE_CALLE = 30f
        private const val ALCANCE_PLAZA = 45f
        /** Lo que debe acercarse otra calle para quitarle el letrero a la que ya estaba. */
        private const val VENTAJA = 4f
        /** El mapa también marca como parque predios con el nombre de quien los usa: solo cuentan los que dicen ser un lugar. */
        private val AREAS = setOf("Alameda", "Bosque", "Campo", "Deportivo", "Explanada", "Jardín", "Parque", "Plaza", "Unidad", "Zona")
        /** «Calle Manuel Acuña» → «Plaza Manuel Acuña». */
        internal fun nombreDePlaza(calle: String): String =
            "Plaza " + if (calle.substringBefore(' ') in TIPOS_DE_CALLE) calle.substringAfter(' ') else calle
        private val TIPOS_DE_CALLE = setOf("Avenida", "Calle", "Callejón", "Calzada", "Cerrada", "Boulevard", "Privada", "Prolongación")
        /** Prefijo de las colisiones que agrega el mundo 3D (se quitan juntas al cambiar de vista). */
        const val PREFIJO = "M3D_"

        /** Número fijo y positivo para un nombre, lejos de los de OpenStreetMap. */
        private fun semilla(nombre: String): Long = nombre.fold(7L) { s, ch -> (s * 31 + ch.code) and 0x3FFFFFFFFFFL } or (1L shl 44)

        /** Convierte la red de calles del juego a metros locales. [datos] aporta nombre y clase donde se conocen. */
        fun calles(red: List<MapWay>, proy: Proyeccion3d, radio: Float, cx: Float, cz: Float, datos: Map<Long, DatosCalle>): List<Calle3d> {
            val s = ArrayList<Calle3d>()
            for (w in red) {
                if (w.nodes.size < 2) continue
                val p = ArrayList<Float>(w.nodes.size * 2)
                var cerca = false
                for (n in w.nodes) {
                    val x = proy.x(n.lon); val z = proy.z(n.lat)
                    if (abs(x - cx) < radio && abs(z - cz) < radio) cerca = true
                    val k = p.size
                    if (k >= 2 && abs(p[k - 2] - x) < 0.3f && abs(p[k - 1] - z) < 0.3f) continue
                    p.add(x); p.add(z)
                }
                if (!cerca || p.size < 4) continue
                val d = datos[w.id]
                val tipo = tipo(d?.clase, w.isForCars)
                s.add(Calle3d(w.id, p.toFloatArray(), mitad(d?.clase, tipo), tipo, d?.nombre))
            }
            return s
        }

        private fun tipo(clase: String?, autos: Boolean): TipoCalle = when (clase) {
            "primary", "secondary", "trunk", "motorway" -> TipoCalle.AVENIDA
            "service" -> TipoCalle.SERVICIO
            "footway", "path", "pedestrian", "steps", "cycleway", "campus" -> TipoCalle.PEATONAL
            null -> if (autos) TipoCalle.CALLE else TipoCalle.PEATONAL
            else -> TipoCalle.CALLE
        }

        private fun mitad(clase: String?, tipo: TipoCalle): Float = when (tipo) {
            TipoCalle.AVENIDA -> if (clase == "primary") 6f else 5.2f
            TipoCalle.CALLE -> if (clase == "tertiary") 4.6f else 4f
            TipoCalle.SERVICIO -> 3.4f
            TipoCalle.PEATONAL -> 1.4f
        }

        fun huellas(l: List<CampusFootprint>, proy: Proyeccion3d): List<Huella3d> = l.mapNotNull { h ->
            if (h.points.size < 3) return@mapNotNull null
            val p = FloatArray(h.points.size * 2)
            h.points.forEachIndexed { i, g -> p[i * 2] = proy.x(g.longitude); p[i * 2 + 1] = proy.z(g.latitude) }
            val clase = when (h.kind) {
                FootprintKind.BUILDING -> if (h.buildingType in ESCUELAS || h.amenity in ESCUELAS) ClaseHuella.ESCUELA else ClaseHuella.EDIFICIO
                FootprintKind.ROOF -> ClaseHuella.TECHO
                FootprintKind.PITCH -> ClaseHuella.CANCHA
                FootprintKind.PARKING -> ClaseHuella.ESTACIONAMIENTO
                FootprintKind.PARK -> ClaseHuella.PARQUE
            }
            Huella3d(h.id, p, h.heightMeters.toFloat(), clase, h.name)
        }

        private val ESCUELAS = setOf("university", "school", "college", "kindergarten")
    }
}
