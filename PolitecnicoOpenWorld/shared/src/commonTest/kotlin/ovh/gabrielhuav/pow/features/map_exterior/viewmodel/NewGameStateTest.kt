package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import ovh.gabrielhuav.pow.domain.models.map.CarModel
import kotlin.test.Test
import kotlin.test.assertEquals

class NewGameStateTest {

    @Test
    fun laPartidaNuevaNoHeredaDineroNiCoche() {
        val anterior = WorldMapState(
            playerMoney = 777,
            isDriving = true,
            isDrivingPoliceCar = true,
            currentVehicleModel = CarModel.SEDAN,
            currentVehicleColor = 1,
            currentVehicleId = "coche",
            vehicleSpeed = 3.0,
            vehicleIsFirstTimeBoarded = false,
            prankedyBoarding = true,
        )
        assertEquals(WorldMapState(), anterior.clearedForNewGame())
    }

    @Test
    fun loQueNoEsDeLaPartidaSeConserva() {
        val anterior = WorldMapState(playerMoney = 777, playerName = "Ana", isMapReady = true)
        assertEquals(WorldMapState(playerName = "Ana", isMapReady = true), anterior.clearedForNewGame())
    }
}
