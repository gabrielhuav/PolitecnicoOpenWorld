package ovh.gabrielhuav.pow.domain.models.ai

import ovh.gabrielhuav.pow.domain.models.map.CarModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** El reparto de coches de la ciudad 3D. */
class Trafico3dTest {
    @Test
    fun casi_ningun_deportivo() {
        // Con los números que usan los cajones (consecutivos por un primo) y con negativos sale lo mismo.
        for (n in listOf<(Int) -> Int>({ it }, { it * 7919 + 353 }, { -it * 31 })) {
            val cuenta = (0 until 10_000).groupingBy { Trafico3d.modelo(n(it)) }.eachCount()
            fun parte(m: CarModel) = (cuenta[m] ?: 0) / 100f
            assertTrue(parte(CarModel.SPORT) in 2.5f..4.5f, "deportivos ${parte(CarModel.SPORT)} %"); assertTrue(parte(CarModel.SUPERCAR) in 0.2f..1f, "súper ${parte(CarModel.SUPERCAR)} %")
            assertTrue(parte(CarModel.SEDAN) in 54f..62f, "sedanes ${parte(CarModel.SEDAN)} %")
        }
        assertEquals(CarModel.entries.toSet(), Trafico3d.PESOS.map { it.first }.toSet()); assertEquals(1000, Trafico3d.PESOS.sumOf { it.second })
    }
}
