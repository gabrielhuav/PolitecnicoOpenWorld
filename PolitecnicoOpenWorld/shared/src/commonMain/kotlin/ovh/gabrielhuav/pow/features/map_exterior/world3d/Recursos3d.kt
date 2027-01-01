package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprint
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.platform.assets.PowAssetNoEncontrado
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.log.powLog
import kotlin.math.abs

/**
 * Archivos del mundo 3D ya leídos: coches, objetos y letreros (un paquete por textura), personajes y campus horneados (las calles son de [PaqueteCalles]).
 * [cargar] lee y descomprime todo a la vez en segundo plano. Si falta un archivo, esa parte queda vacía y lo demás funciona.
 */
class Recursos3d private constructor(
    val kit: PaqueteP3d?,
    val personajes: PaqueteP3d?,
    val campus: List<PaqueteP3d>,
    /** Árboles, puestos y mobiliario con la tercera textura. */
    val objetos: PaqueteP3d? = null,
    /** Señales y rótulos en poste, con la cuarta textura. */
    val letreros: PaqueteP3d? = null,
    /** Personas de GPT, con su propia textura; quién sale dónde está en [ReglasGente]. */
    val gente: PaqueteP3d? = null,
) {
    private val modelos: Map<String, Modelo3d> = modelosDe(kit, 0) + modelosDe(objetos, 2) + modelosDe(letreros, 3)

    init {
        // Ya copiados los modelos que se hornean en la ciudad, lo que va a la tarjeta cambia su luz pintada por la normal.
        kit?.sellarActores(LuzPs1::movil)
        objetos?.sellarActores(LuzPs1::objeto); letreros?.sellarActores { _, _, _ -> LuzPs1.LETRERO }
        for (p in listOfNotNull(personajes, gente)) p.sellarActores(LuzPs1::persona)
    }

    fun modelo(nombre: String): Modelo3d? = modelos[nombre]

    /** Dónde aparece el jugador: la plaza del campus horneado. */
    fun aparicion(): Pair<GeoPoint, Float>? {
        val c = campus.firstOrNull()?.cabecera ?: return null
        val a = c.aparicion ?: return null
        // En el paquete yaw 0 = sur y 90 = este; en el juego el rumbo 0 es el norte.
        return Pair(Proyeccion3d(c.lat0, c.lon0).geo(a.x, a.z), normalizarAngulo(((180.0 - a.yaw) * kotlin.math.PI / 180.0).toFloat()))
    }

    /**
     * Arma el mundo alrededor de [centro]. [red] son las calles que usa el juego; donde hay paquete se usan sus datos para
     * saber nombre y ancho. Tarda (décimas de segundo): segundo plano.
     */
    fun mundo(centro: GeoPoint, red: List<MapWay>, huellas: List<CampusFootprint>, proyAnterior: Proyeccion3d?): Mundo3d {
        val proy = proyAnterior?.takeIf { abs(it.x(centro.longitude)) < RADIO_ORIGEN && abs(it.z(centro.latitude)) < RADIO_ORIGEN } ?: origen(centro)
        val puestos = campus.mapNotNull { p ->
            val dx = proy.x(p.cabecera.lon0); val dz = proy.z(p.cabecera.lat0)
            if (abs(dx - proy.x(centro.longitude)) < RADIO_CAMPUS && abs(dz - proy.z(centro.latitude)) < RADIO_CAMPUS) CampusPuesto(p, dx, dz) else null
        }
        val paquete = PaqueteCalles.en(centro.latitude, centro.longitude)
        val cx = proy.x(centro.longitude); val cz = proy.z(centro.latitude)
        val calles = Mundo3d.calles(red, proy, RADIO_CIUDAD, cx, cz, PaqueteCalles.datosIncluidos)
        val reales = paquete?.huellas(proy) ?: conIncluidas(centro, Mundo3d.huellas(huellas, proy), proy)
        val plan = CiudadPlan(calles, reales, puestos.map { it.perimetro }, puestos.flatMap { it.puertas })
        for (c in puestos) c.registrarEn(plan)
        return Mundo3d(proy, puestos, plan, ::modelo)
    }

    /** Junto a la orilla de una zona incluida, sus edificios siguen siendo los mismos que se veían desde adentro. */
    private fun conIncluidas(centro: GeoPoint, bajadas: List<Huella3d>, proy: Proyeccion3d): List<Huella3d> {
        val cerca = PaqueteCalles.incluidos.filter { it.toca(centro.latitude, centro.longitude, RADIO_CIUDAD.toDouble()) }.flatMap { it.huellas(proy) }
        if (cerca.isEmpty()) return bajadas
        val ya = cerca.mapTo(HashSet()) { it.id }
        return cerca + bajadas.filter { it.id !in ya }
    }

    /** Cerca de un campus horneado el origen es el del paquete: así sus zonas y las de la ciudad comparten cuadrícula. */
    private fun origen(centro: GeoPoint): Proyeccion3d {
        for (p in campus) {
            val pr = Proyeccion3d(p.cabecera.lat0, p.cabecera.lon0)
            if (abs(pr.x(centro.longitude)) < RADIO_ORIGEN && abs(pr.z(centro.latitude)) < RADIO_ORIGEN) return pr
        }
        return Proyeccion3d(centro.latitude, centro.longitude)
    }

    companion object {
        /** Metros de ciudad que se planean alrededor del jugador. */
        const val RADIO_CIUDAD = 900f
        private const val RADIO_CAMPUS = 1500f
        /** Más lejos que esto se cambia de origen y todo se rearma: un float todavía distingue 1 mm a esta distancia. */
        private const val RADIO_ORIGEN = 16_000f
        private const val ETIQUETA = "Mundo3d"
        /** El primero es donde empieza el mundo abierto; en la ESCOM ocurre la campaña. */
        private val CAMPUS = listOf("WORLD3D/uam_azc.p3d", "WORLD3D/escom.p3d")

        /** Los modelos de un paquete ya listos para copiarse, con la textura que les toca. */
        fun modelosDe(p: PaqueteP3d?, textura: Int): Map<String, Modelo3d> =
            p?.let { k -> k.cabecera.modelos.filter { it.nv > 0 && !it.n.endsWith("_fino") }.associate { it.n to k.modelo(it, textura) } }.orEmpty()

        private fun paquete(ruta: String): PaqueteP3d? = try {
            PaqueteP3d.leer(PowAssets.bytes(ruta)).also { if (it == null) powLog(ETIQUETA, "Paquete dañado: $ruta") }
        } catch (e: PowAssetNoEncontrado) {
            powLog(ETIQUETA, "Falta $ruta: ${e.message}")
            null
        }

        suspend fun cargar(): Recursos3d = withContext(Dispatchers.Default) {
            val campus = CAMPUS.map { async { paquete(it)?.sellarMundo() } }
            val kit = async { paquete("WORLD3D/kit.p3d") }
            val objetos = async { paquete("WORLD3D/objetos.p3d") }
            val letreros = async { paquete("WORLD3D/letreros.p3d") }
            val personajes = async { paquete("WORLD3D/personajes.p3d") }
            val gente = async { paquete("WORLD3D/gente.p3d") }
            val calles = async { PaqueteCalles.incluidos.size }
            Recursos3d(kit.await(), personajes.await(), campus.awaitAll().filterNotNull(), objetos.await(), letreros.await(), gente.await()).also { calles.await() }
        }
    }
}
