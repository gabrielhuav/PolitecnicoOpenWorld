package ovh.gabrielhuav.pow.domain.models.ai

import ovh.gabrielhuav.pow.domain.models.map.CarModel

/**
 * Qué coches circulan en la ciudad 3D. Visto desde la banqueta, el sorteo parejo del mapa plano ponía un deportivo en cada esquina: aquí
 * casi todos son coches de diario y un superdeportivo es una rareza.
 */
object Trafico3d {
    /** Cada tipo con su parte de mil. */
    val PESOS: List<Pair<CarModel, Int>> = listOf(
        CarModel.SEDAN to 580, CarModel.SUV to 140, CarModel.VAN to 120, CarModel.WAGON to 120, CarModel.SPORT to 35, CarModel.SUPERCAR to 5,
    )

    /** El que le toca a [n], un entero cualquiera. */
    fun modelo(n: Int): CarModel {
        var k = n.mod(PESOS.sumOf { it.second })
        for ((m, peso) in PESOS) { k -= peso; if (k < 0) return m }
        return CarModel.SEDAN
    }
}
