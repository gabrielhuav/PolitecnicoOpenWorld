package ovh.gabrielhuav.pow.domain.models.survival

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StreetFoodTest {
    @Test
    fun `cada comida se vende en algun puesto y ninguno repite`() {
        val puestos = listOf("puesto_tacos", "puesto_tortas", "puesto_tamales", "puesto_elotes", "carrito_hot_dogs", "puesto_frutas")
        val vendidas = puestos.flatMap { StreetFoodRules.menuOf(it) }
        assertEquals(StreetFood.entries.toSet(), vendidas.toSet())
        assertEquals(vendidas.size, vendidas.toSet().size)
        assertTrue(StreetFoodRules.menuOf("puesto_ropa").isEmpty())
    }

    /** Ningún antojo debe rendir mucho más por peso que la pizza del campus: dejaría sin sentido a los demás. */
    @Test
    fun `los precios van parejos con la pizza`() {
        val pizza = 40.0 / SurvivalRules.priceOf(SurvivalItem.PIZZA)
        StreetFood.entries.forEach { assertTrue((it.hunger + it.thirst) / it.price in pizza * 0.8..pizza * 1.6, it.name) }
    }

    @Test
    fun `comer no pasa de cien y lleno no cobra`() {
        val sin = InfectionState()
        val r = StreetFoodRules.consume(StreetFood.ATOLE, SurvivalNeeds(hunger = 95.0, thirst = 50.0), sin)
        assertEquals(100.0, r.needs.hunger)
        assertEquals(75.0, r.needs.thirst)
        assertTrue(r.effective)
        assertFalse(StreetFoodRules.consume(StreetFood.TORTA, SurvivalNeeds(), sin).effective)
    }

    private val tacos = StreetFoodRules.menuOf("puesto_tacos")

    private fun venta(
        food: StreetFood = StreetFood.TACO_AL_PASTOR, menu: List<StreetFood> = tacos, money: Int = 12, survival: Boolean = false,
        blackout: Boolean = false, needs: SurvivalNeeds = SurvivalNeeds(hunger = 50.0), health: Float = 50f,
    ) = StreetFoodRules.sale(food, menu, money, survival, blackout, needs, InfectionState(), health, 100f)

    @Test
    fun `se vende con el dinero justo y sin el no`() {
        for (survival in listOf(false, true)) {
            assertEquals(FoodSale.SOLD, venta(survival = survival))
            assertEquals(FoodSale.NO_MONEY, venta(money = 11, survival = survival))
        }
    }

    @Test
    fun `no cobra lo que no sirve`() {
        assertEquals(FoodSale.NOT_NEEDED, venta(health = 100f))
        assertEquals(FoodSale.SOLD, venta(health = 99f))
        // Con supervivencia deciden el hambre y la sed, no la salud.
        assertEquals(FoodSale.NOT_NEEDED, venta(survival = true, needs = SurvivalNeeds(), health = 50f))
        assertEquals(FoodSale.SOLD, venta(survival = true, health = 100f))
        // Lleno pero con sed, el atole sí sirve y el taco no.
        val sed = SurvivalNeeds(hunger = 100.0, thirst = 40.0)
        assertEquals(FoodSale.SOLD, venta(StreetFood.ATOLE, StreetFoodRules.menuOf("puesto_tamales"), survival = true, needs = sed))
        assertEquals(FoodSale.NOT_NEEDED, venta(survival = true, needs = sed))
    }

    @Test
    fun `el apagon solo cierra en supervivencia y cada puesto vende lo suyo`() {
        assertEquals(FoodSale.BLACKOUT, venta(survival = true, blackout = true))
        assertEquals(FoodSale.SOLD, venta(survival = false, blackout = true))
        assertEquals(FoodSale.CLOSED, venta(StreetFood.TORTA, money = 500))
        assertEquals(FoodSale.CLOSED, venta(menu = emptyList()))
    }
}
