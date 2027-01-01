// domain/models/zombie/ZombieDoorSpawn.kt
package ovh.gabrielhuav.pow.domain.models.zombie

import kotlin.math.abs

/**
 * Dónde aparece el jugador al cruzar una puerta de interiores. Lo usa `ZombieInteriorViewModel.goToRoom`;
 * vive aparte, sin Android, para poder probarlo (`ZombieDoorSpawnTest`).
 */
object ZombieDoorSpawn {

    /** Margen (~4 % de la sala) para quedar pegado a la puerta pero FUERA de su hitbox. */
    private const val MARGIN = 0.04f

    /**
     * ¿Ir de [from] a [to] es volver de un edificio al lobby de SU campus? Entonces se aparece junto a la
     * puerta del lobby que lleva a ese edificio. ⚠️ El salón de la M2 es tipo LOBBY (zona segura) pero NO
     * es un lobby de campus: si se tratara como tal, el punto se calcularía con la puerta «Edificio
     * Principal» del lobby (otra imagen) y el jugador aparecería fuera del aula dibujada.
     */
    fun returnsToCampusLobby(from: ZombieRoom, to: ZombieRoom): Boolean =
        to.type == ZoneType.LOBBY && from.type == ZoneType.BUILDING &&
            to.id != ZombieRoomCatalog.ESCOM_SALON_M2_ID

    /**
     * Punto (fracción de [target]) junto a la puerta de [target] que regresa a [fromRoomId], o null si no
     * hay. ⚠️ Queda JUSTO FUERA del hitbox: `onInteract` dispara la puerta que contiene al jugador, así que
     * aparecer dentro haría que la siguiente X lo regresara (rebote). Sale por la orilla de la puerta que
     * da al interior: el eje donde la puerta está más descentrada, hacia el centro.
     */
    fun besideBackDoor(target: ZombieRoom, fromRoomId: String): NormPoint? {
        val r = target.doors.firstOrNull { it.targetRoomId == fromRoomId }?.hitboxFrac ?: return null
        val fx = (r.left + r.right) * 0.5f
        val fy = (r.top + r.bottom) * 0.5f
        val halfW = (r.right - r.left) * 0.5f
        val halfH = (r.bottom - r.top) * 0.5f
        var sx = fx
        var sy = fy
        if (abs(0.5f - fx) >= abs(0.5f - fy)) {
            sx = fx + (if (0.5f - fx >= 0f) 1f else -1f) * (halfW + MARGIN)
        } else {
            sy = fy + (if (0.5f - fy >= 0f) 1f else -1f) * (halfH + MARGIN)
        }
        return NormPoint(sx.coerceIn(0.04f, 0.96f), sy.coerceIn(0.04f, 0.96f))
    }
}
