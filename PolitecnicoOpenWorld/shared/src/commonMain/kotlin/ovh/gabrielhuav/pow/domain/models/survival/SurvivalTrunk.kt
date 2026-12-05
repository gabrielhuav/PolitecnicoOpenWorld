package ovh.gabrielhuav.pow.domain.models.survival

// Cajuela de los coches estacionados (t80/t04): X junto a uno la registra una vez por enfriamiento. Lo que hay es estable por
// coche (sale de su id) y casi siempre poco. Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object TrunkRules {
    /** Debe empezar con [SurvivalLoot.ID_PREFIX]: así X lo enruta al botín de supervivencia y no al aviso de coleccionable. */
    const val ID_PREFIX = SurvivalLoot.ID_PREFIX + "c_"
    /** A esta distancia (m) del coche aparece el punto para registrar su cajuela. */
    const val REACH_METERS = 3.5
    /** Cuánto tarda una cajuela en volver a tener algo (ms de reloj real). */
    const val COOLDOWN_MS = 25L * 60L * 1000L

    fun key(carId: String): String = ID_PREFIX + carId

    fun isTrunkKey(id: String): Boolean = id.startsWith(ID_PREFIX)

    /**
     * Lo que guarda la cajuela del coche [carId]; vacío 1 de cada 6 veces. Con una palanca en la mano ([crowbar], t97) se fuerza
     * la tapa y en 1 de cada [PRY_EVERY] cajuelas aparece además una refacción (hash aparte: no cambia cuáles están vacías).
     */
    fun gainsFor(carId: String, crowbar: Boolean = false): List<SearchGain> =
        baseGains(carId) + keyGains(carId) + pryGains(carId, crowbar)

    private const val PRY_EVERY = 3

    private fun pryGains(carId: String, crowbar: Boolean): List<SearchGain> =
        if (crowbar && stableHash(carId + "#palanca") % PRY_EVERY == 0) listOf(SearchGain.REFACCION) else emptyList()

    /** t80: 1 de cada [KEY_EVERY] cajuelas guarda además las llaves de otro coche (hash aparte: no cambia cuáles están vacías). */
    private fun keyGains(carId: String): List<SearchGain> = if (stableHash(carId + "#llave") % KEY_EVERY == 0) listOf(SearchGain.LLAVE) else emptyList()

    private const val KEY_EVERY = 8

    private fun baseGains(carId: String): List<SearchGain> = when (stableHash(carId) % 6) {
        0 -> listOf(SearchGain.BIDON)
        1 -> listOf(SearchGain.VENDA)
        2 -> listOf(SearchGain.REFRESCO, SearchGain.PIZZA)
        3 -> listOf(SearchGain.TABLON)
        4 -> listOf(SearchGain.CRUDA)
        else -> emptyList()
    }

    /** FNV-1a de 32 bits, siempre >= 0: no depende de `hashCode` (estable entre plataformas). */
    internal fun stableHash(text: String): Int {
        var h = -2128831035
        for (ch in text) {
            h = h xor ch.code
            h *= 16777619
        }
        return h and Int.MAX_VALUE
    }
}
