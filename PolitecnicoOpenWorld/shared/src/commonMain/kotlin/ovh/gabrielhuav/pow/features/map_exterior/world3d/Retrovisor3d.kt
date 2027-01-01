package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.max
import kotlin.math.min

/**
 * El vidrio del retrovisor de la puerta de quien maneja, en metros del modelo: de [adentro] a [afuera] a lo ancho y de [abajo] a
 * [arriba]. En la malla es una caja lisa y desde el volante solo se veía su costado, como un bloque negro. El vidrio va girado hacia
 * los ojos, igual que en un coche de verdad: la orilla de adentro al fondo de la caja ([zAdentro]) y la de afuera al frente ([zAfuera]).
 */
class Retrovisor3d private constructor(
    val adentro: Float, val afuera: Float, val abajo: Float, val arriba: Float, val zAdentro: Float, val zAfuera: Float,
) {
    companion object {
        private const val ORILLA = 0.012f

        /** El retrovisor es lo que más sobresale del coche. `null` si no hay nada así junto a los ojos (motos, camiones de caja). */
        fun medir(m: Modelo3d): Retrovisor3d? {
            val a = m.parte.asiento
            if (a.size < 3 || a[0] < 0.1f) return null
            val tope = m.parte.max[0]; val p = m.pos
            var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
            for (i in 0 until p.size / 3) {
                if (p[i * 3] < tope - ORILLA) continue
                y0 = min(y0, p[i * 3 + 1]); y1 = max(y1, p[i * 3 + 1]); z0 = min(z0, p[i * 3 + 2]); z1 = max(z1, p[i * 3 + 2])
            }
            // Una salpicadera o una caja de carga también pueden ser lo más ancho: esas no son chicas ni van a la altura de los ojos.
            val chica = y1 - y0 in 0.05f..0.6f && z1 - z0 < 0.3f
            if (!chica || z0 < a[2] || z0 > a[2] + 1.3f || y1 < a[1] - 0.5f) return null
            // Hasta dónde llega la caja hacia la puerta. Solo la mitad de arriba: abajo va el brazo que la sostiene.
            var adentro = tope
            for (i in 0 until p.size / 3) {
                val x = p[i * 3]
                if (x > tope - 0.22f && p[i * 3 + 1] in (y0 + y1) / 2f..y1 + 0.001f && p[i * 3 + 2] in z0 - 0.001f..z1 + 0.001f) adentro = min(adentro, x)
            }
            return if (tope - adentro < 0.06f) null else Retrovisor3d(adentro, tope - ORILLA, y0 + ORILLA, y1 - ORILLA, z1 - ORILLA, z0)
        }
    }
}
