package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

/**
 * El estado del mapa sin lo que pertenece a la partida anterior: dinero y vehículo (D-29).
 *
 * El ViewModel del mundo dura lo que la actividad, así que «NUEVA PARTIDA» sin cerrar la app empezaba con el
 * dinero de la otra y conduciendo su coche. Lo que es del teléfono o del mundo (ajustes, mapa) no se toca.
 */
fun WorldMapState.clearedForNewGame(): WorldMapState = copy(
    playerMoney = 0,
    isDriving = false,
    isDrivingPoliceCar = false,
    currentVehicleModel = null,
    currentVehicleColor = null,
    currentVehicleId = null,
    vehicleSpeed = 0.0,
    vehicleIsFirstTimeBoarded = true,
    prankedyBoarding = false,
)
