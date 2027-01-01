package ovh.gabrielhuav.pow.domain.models.ai

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.CarPaints
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcNavState
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.VehicleFootprint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

// Coches estacionados en los cajones de un campus 3D: se pueden robar y registrar como cualquier otro. No arrancan solos
// (no tienen camino propio) y solo existen los más cercanos al jugador.

/** Lugar para un coche: [angulo] es el `rotationAngle` que lleva el NPC. */
class Cajon3d(val lugar: GeoPoint, val angulo: Float)

/** Cajones del mundo cargado y cuáles ya se llenaron: el que te llevas no reaparece hasta que te alejas. */
class Cajones3d(val lugares: List<Cajon3d>) {
    internal val usados = HashSet<Int>()
    internal var estrenado = false
    /** Ids de los coches del jugador: su cajón no se rellena, porque el nuevo llevaría el mismo id. */
    internal var protegidos: Set<String> = emptySet()
}

internal const val PREFIJO_CAJON = "PARKED_C3D_"
private const val METROS_CERCA = 130.0
private const val METROS_LEJOS = 190.0
/** Nadie quiere que le aparezca un coche encima. */
private const val METROS_ENCIMA = 5.0
private const val MAXIMO = 16

private fun metros(a: GeoPoint, b: GeoPoint): Double {
    val dy = (a.latitude - b.latitude) * 111_320.0
    val dx = (a.longitude - b.longitude) * 111_320.0 * cos(a.latitude * PI / 180.0)
    return sqrt(dx * dx + dy * dy)
}

private fun huella(n: Npc) = VehicleFootprint(n.location, (n.rotationAngle + 90f) % 360f, n.carModel.collisionDimensions)

/**
 * Pone y quita coches según dónde anda el jugador. [presentes] son los NPC vivos; devuelve los que hay que agregar y los ids
 * que hay que quitar. Al estrenar el mundo se llenan todos; después, solo los que [aLaVista] dice que no se están viendo.
 */
internal fun Cajones3d.actualizar(
    jugador: GeoPoint, presentes: Collection<Npc>, densidad: Float, aLaVista: ((Double, Double) -> Boolean)?,
): Pair<List<Npc>, Set<String>> {
    val fuera = HashSet<String>()
    var vivos = presentes.count { it.id.startsWith(PREFIJO_CAJON) }
    val nuevos = ArrayList<Npc>()
    val tope = (MAXIMO * densidad).toInt()
    val orden = lugares.indices.map { it to metros(jugador, lugares[it].lugar) }.sortedBy { it.second }
    for ((i, d) in orden) {
        if (d > METROS_LEJOS && usados.remove(i)) { fuera.add(PREFIJO_CAJON + i); continue }
        if (d > METROS_CERCA || d < METROS_ENCIMA || vivos >= tope || i in usados || PREFIJO_CAJON + i in protegidos) continue
        val c = lugares[i]
        if (estrenado && aLaVista?.invoke(c.lugar.latitude, c.lugar.longitude) == true) continue
        val coche = Npc(
            id = PREFIJO_CAJON + i, type = NpcType.CAR, location = c.lugar, rotationAngle = c.angulo, speed = 0.0,
            carModel = CarModel.entries[(i * 7 + 3) % CarModel.entries.size], carColor = CarPaints.pick(i * 31 + 5),
            navState = NpcNavState.PARKED, isRemote = false,
        )
        val h = huella(coche)
        if ((presentes + nuevos).any { it.type == NpcType.CAR && metros(it.location, c.lugar) < 8.0 && h.intersects(huella(it)) }) continue
        usados.add(i); vivos++
        nuevos.add(coche)
    }
    estrenado = true
    return Pair(nuevos, fuera)
}
