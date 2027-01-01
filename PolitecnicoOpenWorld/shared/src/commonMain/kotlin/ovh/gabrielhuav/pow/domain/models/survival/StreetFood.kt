package ovh.gabrielhuav.pow.domain.models.survival

/**
 * Lo que se come en los puestos de la calle. El nombre en minúsculas es el del dibujo (`icono_<nombre>`).
 * [hunger], [thirst] y [health] son lo que devuelve; la referencia es la pizza del campus ($15, 40 de hambre, 20 de salud).
 * Si se agregan más, van AL FINAL (viajan por nombre).
 */
enum class StreetFood(val price: Int, val hunger: Double, val thirst: Double = 0.0, val health: Float) {
    TACO_AL_PASTOR(12, 30.0, health = 15f),
    TACO_SUADERO(12, 30.0, health = 15f),
    QUESADILLA(18, 45.0, health = 20f),
    GORDITA(18, 45.0, health = 20f),
    TLACOYO(16, 40.0, health = 20f),
    TORTA(28, 70.0, health = 30f),
    HAMBURGUESA(28, 70.0, health = 30f),
    TAMAL(14, 35.0, health = 15f),
    ATOLE(12, 15.0, 25.0, 10f),
    ELOTE(16, 35.0, health = 15f),
    ESQUITES(18, 40.0, health = 20f),
    MANGO_CHILE(14, 20.0, 20.0, 15f),
    MANZANA(6, 12.0, 6.0, 8f),
    PLATANO(5, 14.0, health = 8f),
    NARANJA(6, 8.0, 16.0, 8f);

    val icon: String get() = "SPRITES/ICONS/icono_${name.lowercase()}.webp"

    companion object {
        fun fromName(name: String): StreetFood? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** Qué pasa al pedir algo en un puesto: solo [SOLD] cobra. */
enum class FoodSale { SOLD, NO_MONEY, NOT_NEEDED, BLACKOUT, CLOSED }

/** Qué vende cada modelo de puesto del mundo 3D y cuánto hace lo que se compra. */
object StreetFoodRules {
    /** A qué distancia (m) se puede pedir: la del mostrador más un paso. */
    const val REACH_METERS = 2.6

    private val TAQUERIA = listOf(StreetFood.TACO_AL_PASTOR, StreetFood.TACO_SUADERO, StreetFood.QUESADILLA, StreetFood.GORDITA, StreetFood.TLACOYO)
    private val ELOTERO = listOf(StreetFood.ELOTE, StreetFood.ESQUITES)
    private val menus = mapOf(
        "puesto_tacos" to TAQUERIA,
        "puesto_tacos_rojo" to TAQUERIA,
        "puesto_tacos_blanco" to TAQUERIA,
        "puesto_tortas" to listOf(StreetFood.TORTA),
        "puesto_tamales" to listOf(StreetFood.TAMAL, StreetFood.ATOLE),
        "puesto_elotes" to ELOTERO,
        "carrito_elotes" to ELOTERO,
        "carrito_hot_dogs" to listOf(StreetFood.HAMBURGUESA),
        "puesto_frutas" to listOf(StreetFood.MANGO_CHILE, StreetFood.MANZANA, StreetFood.PLATANO, StreetFood.NARANJA),
    )

    /** Vacío = ese puesto no vende comida (ropa, periódicos, flores…). */
    fun menuOf(model: String): List<StreetFood> = menus[model].orEmpty()

    /**
     * ¿Se vende [food]? Con supervivencia manda el hambre y la sed (y el apagón cierra, como en la tienda del campus); sin ella, la salud.
     * [menu] = lo que vende el puesto que está al alcance; vacío si ya no hay ninguno.
     */
    fun sale(
        food: StreetFood, menu: List<StreetFood>, money: Int, survival: Boolean, blackout: Boolean,
        needs: SurvivalNeeds, infection: InfectionState, health: Float, maxHealth: Float,
    ): FoodSale {
        val useful = if (survival) consume(food, needs, infection).effective else health < maxHealth
        return when {
            food !in menu -> FoodSale.CLOSED
            survival && blackout -> FoodSale.BLACKOUT
            !useful -> FoodSale.NOT_NEEDED
            money < food.price -> FoodSale.NO_MONEY
            else -> FoodSale.SOLD
        }
    }

    fun consume(food: StreetFood, needs: SurvivalNeeds, infection: InfectionState): SurvivalConsumeResult {
        val updated = needs.copy(
            hunger = (needs.hunger + food.hunger).coerceAtMost(100.0),
            thirst = (needs.thirst + food.thirst).coerceAtMost(100.0),
        )
        return SurvivalConsumeResult(updated, infection, food.health, updated != needs)
    }
}
