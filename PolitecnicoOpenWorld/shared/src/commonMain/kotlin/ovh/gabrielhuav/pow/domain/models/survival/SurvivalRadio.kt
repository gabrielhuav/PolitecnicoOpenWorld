package ovh.gabrielhuav.pow.domain.models.survival

// Radio portátil (t25, tanda 3): encendida emite un aviso corto cada rato con noticias del brote (día, clima, cortes de luz y agua) y
// gasta una pila cada pocos avisos. No se guarda. Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

/** Al final de la lista de valores: no insertar en medio. */
enum class RadioNews { DAY, WEATHER, POWER, WATER, TIP }

object RadioRules {
    /** Tiempo entre avisos (ms de reloj real). */
    const val PERIOD_MS = 90_000L
    /** Cada tantos avisos se gasta una pila. */
    const val PILA_EVERY = 6
    /** Tipos de noticia que se reparten en orden. */
    private val CYCLE = RadioNews.entries

    fun canTurnOn(pilas: Int): Boolean = pilas > 0

    /** ¿Toca emitir? */
    fun due(nowMs: Long, lastMs: Long): Boolean = nowMs - lastMs >= PERIOD_MS

    /** La noticia del aviso número [index] (0, 1, 2...), en ciclo. */
    fun newsAt(index: Int): RadioNews = CYCLE[((index % CYCLE.size) + CYCLE.size) % CYCLE.size]

    /** ¿Este aviso gasta una pila? Se gasta con el primero de cada tanda de [PILA_EVERY] (el aviso 0 es gratis al encender: ya costó la pila). */
    fun spendsPila(index: Int): Boolean = index > 0 && index % PILA_EVERY == 0
}
