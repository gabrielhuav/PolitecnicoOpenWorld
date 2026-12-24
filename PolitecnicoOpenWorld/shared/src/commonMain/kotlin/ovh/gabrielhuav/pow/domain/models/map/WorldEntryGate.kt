package ovh.gabrielhuav.pow.domain.models.map

import kotlin.math.abs

/** Cuándo están listos los edificios propios del juego para quitar la pantalla de carga del mundo abierto. */
object WorldEntryGate {
    /** Cerca = a menos de 0.02° (~2 km) en latitud y longitud. */
    const val NEARBY_DEGREES = 0.02

    fun nearby(landmarks: List<Landmark>, lat: Double, lon: Double): List<Landmark> = landmarks.filter {
        abs(it.location.latitude - lat) < NEARBY_DEGREES && abs(it.location.longitude - lon) < NEARBY_DEGREES
    }

    /**
     * [landmarks] vacía = la base de datos aún no responde: se espera. Con la lista cargada (llega entera de una vez),
     * basta que los cercanos estén decodificados; si no hay ninguno cerca, no hay nada que esperar.
     */
    fun landmarksReady(landmarks: List<Landmark>, nearby: List<Landmark>, isDecoded: (String) -> Boolean): Boolean =
        landmarks.isNotEmpty() && nearby.all { isDecoded(it.assetPath) }
}
