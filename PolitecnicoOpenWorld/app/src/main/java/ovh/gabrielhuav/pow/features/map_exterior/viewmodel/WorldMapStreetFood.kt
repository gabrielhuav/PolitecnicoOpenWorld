package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.survival.BlackoutRules
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.domain.models.survival.FoodSale
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.StreetFoodRules
import ovh.gabrielhuav.pow.domain.models.survival.TrainRules
import ovh.gabrielhuav.pow.features.map_exterior.world3d.CiudadPlan
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Objeto3d
import ovh.gabrielhuav.pow.shared.recursos.*

// Puestos de la calle del mundo 3D que venden comida: aviso al acercarse, menú con X y cobro. Las reglas (menús, precios, qué se
// vende y qué no) están en StreetFood.kt. Todo es del propio jugador: en multijugador no se manda nada, cada quien compra lo suyo.

private const val BUSCAR_PUESTO_MS = 250L
private const val AVISO_PUESTO_MS = 3000L

/** Lo que se respeta un aviso ajeno. Casi todos se quitan solos antes; los de misión no se quitan nunca y taparían el del puesto. */
internal const val ESPERA_AVISO_MS = 4500L

/** Mide cuánto lleva en pantalla el mismo aviso, para saber cuándo se puede poner otro encima. */
internal class EsperaAviso {
    private var texto: String? = null
    private var desdeMs = 0L

    /** ¿Ya se puede reemplazar [actual]? Hay que llamarla seguido, también lejos de los puestos: así cuenta desde que salió. */
    fun yaSeLeyo(actual: String?, ahora: Long): Boolean {
        if (actual != texto) { texto = actual; desdeMs = ahora }
        return actual == null || ahora - desdeMs >= ESPERA_AVISO_MS
    }
}

/** El puesto de comida en pie más cercano a (x, z) y al alcance. Solo mira las zonas de 64 m que toca ese círculo (casi siempre una). */
internal fun puestoDeComida(plan: CiudadPlan, x: Float, z: Float): Objeto3d? {
    val r = StreetFoodRules.REACH_METERS.toFloat()
    var mejor: Objeto3d? = null
    var d2 = r * r
    for (i in CiudadPlan.indice(x - r)..CiudadPlan.indice(x + r)) for (j in CiudadPlan.indice(z - r)..CiudadPlan.indice(z + r)) {
        val l = plan.zona(i, j)?.objetos ?: continue
        for (k in l.indices) {
            val o = l[k]
            val d = (o.x - x) * (o.x - x) + (o.z - z) * (o.z - z)
            if (d > d2 || o.tirado || StreetFoodRules.menuOf(o.modelo).isEmpty()) continue
            mejor = o; d2 = d
        }
    }
    return mejor
}

/** ¿Se puede comprar ahora? No al volante, ni muerto, ni cargando, ni perseguido, ni en plena plática de una misión. */
private fun WorldMapViewModel.puedeComprarComida(s: WorldMapState, aqui: GeoPoint): Boolean =
    en3d && worldMapForeground && mundoListo && !s.isDriving && !s.showWastedScreen && !s.showMissionFailed && playerHealth > 0f &&
        s.storyConvoText == null && wantedManager.state.value.wantedLevel == 0 &&
        !anyAggressorAdjacent(aqui, System.currentTimeMillis()) && nearestZombieMeters() > TrainRules.ZOMBIE_METERS

/** Lo que usa la X antes que un puesto: estaciones, puertas, objetos, gatos y vendedores. */
private fun WorldMapViewModel.xOcupada(): Boolean = collectiblesManager.state.value.nearbyCollectible != null ||
    transitTeleportManager.state.value.run { nearbyMetroStation != null || nearbyMetrobusStation != null }

/** Modelo del puesto al que se le puede comprar desde [aqui] en este momento. */
private fun WorldMapViewModel.puestoAlAlcance(aqui: GeoPoint): String? {
    if (!en3d) return null
    val mundo = motor3d.mundo ?: return null
    val puesto = puestoDeComida(mundo.plan, mundo.proy.x(aqui.longitude), mundo.proy.z(aqui.latitude)) ?: return null
    return puesto.modelo.takeIf { puedeComprarComida(_uiState.value, aqui) }
}

/** Cuatro veces por segundo: avisa al llegar a un puesto y cierra el menú cuando deja de valer. */
internal fun WorldMapViewModel.updateStreetFoodTick(location: GeoPoint) {
    val s = estado3d
    val ahora = SystemClock.elapsedRealtime()
    if (ahora - s.puestoBuscadoMs < BUSCAR_PUESTO_MS) return
    s.puestoBuscadoMs = ahora
    val previo = _uiState.value.interactionPrompt
    val leido = s.avisoPrevio.yaSeLeyo(previo, ahora)
    val puesto = puestoAlAlcance(location)
    val abierto = _uiState.value.streetFoodStall
    if (abierto != null && abierto != puesto) closeStreetFoodMenu()
    val libre = puesto.takeUnless { xOcupada() }
    if (libre == s.puestoComida) return
    // Si hay otro aviso en pantalla se deja leer un rato; el botón ya funciona mientras tanto.
    if (libre != null && !leido) return
    s.puestoComida = libre
    if (libre != null) viewModelScope.launch {
        val aviso = getString(Res.string.food_press_x)
        _uiState.update {
            val cabe = it.interactionPrompt == null || it.interactionPrompt == previo
            if (cabe && it.streetFoodStall == null) it.copy(interactionPrompt = aviso) else it
        }
        val hasta = SystemClock.elapsedRealtime() + AVISO_PUESTO_MS
        while (SystemClock.elapsedRealtime() < hasta && s.puestoComida != null && _uiState.value.streetFoodStall == null) delay(100)
        _uiState.update { if (it.interactionPrompt == aviso) it.copy(interactionPrompt = null) else it }
    }
}

/** La X sin nada más que hacer: si hay un puesto de comida enfrente, abre su menú. */
internal fun WorldMapViewModel.openStreetFoodMenu() {
    val puesto = _uiState.value.currentLocation?.let { puestoAlAlcance(it) } ?: return
    _uiState.update { it.copy(streetFoodStall = puesto) }
}

internal fun WorldMapViewModel.closeStreetFoodMenu() {
    _uiState.update { it.copy(streetFoodStall = null) }
}

/** Compra y come. Solo [FoodSale.SOLD] cobra, y cierra el menú: el segundo toque de un doble toque ya no encuentra nada abierto. */
internal fun WorldMapViewModel.buyStreetFood(food: StreetFood): FoodSale {
    val menu = _uiState.value.streetFoodStall
    val aqui = _uiState.value.currentLocation
    if (menu == null || aqui == null || puestoAlAlcance(aqui) != menu) {
        closeStreetFoodMenu()
        return FoodSale.CLOSED
    }
    val sv = survivalManager.state.value
    val venta = StreetFoodRules.sale(
        food, StreetFoodRules.menuOf(menu), _uiState.value.playerMoney, sv.enabled, BlackoutRules.active(DayRules.daysSurvived(sv.activeMs)),
        sv.needs, sv.infection, playerHealth, maxPlayerHealth,
    )
    if (venta == FoodSale.NO_MONEY) soundManager.playEffect(Son.SIN_DINERO)
    else if (venta == FoodSale.NOT_NEEDED || venta == FoodSale.BLACKOUT) soundManager.playEffect(Son.ERROR)
    if (venta != FoodSale.SOLD) return venta
    // Quien cierra el menú es quien cobra: así, aunque lleguen dos toques, se paga una vez.
    if (_uiState.getAndUpdate { it.copy(streetFoodStall = null) }.streetFoodStall == null) return FoodSale.CLOSED
    addMoney(-food.price, suena = false)
    if (sv.enabled) survivalManager.eat(food)
    heal(food.health)
    sonarCompra(food)
    viewModelScope.launch { showSurvivalPrompt(getString(Res.string.food_eaten, getString(food.nameRes), food.price)) }
    return FoodSale.SOLD
}

internal val StreetFood.nameRes: StringResource
    get() = when (this) {
        StreetFood.TACO_AL_PASTOR -> Res.string.food_taco_al_pastor
        StreetFood.TACO_SUADERO -> Res.string.food_taco_suadero
        StreetFood.QUESADILLA -> Res.string.food_quesadilla
        StreetFood.GORDITA -> Res.string.food_gordita
        StreetFood.TLACOYO -> Res.string.food_tlacoyo
        StreetFood.TORTA -> Res.string.food_torta
        StreetFood.HAMBURGUESA -> Res.string.food_hamburguesa
        StreetFood.TAMAL -> Res.string.food_tamal
        StreetFood.ATOLE -> Res.string.food_atole
        StreetFood.ELOTE -> Res.string.food_elote
        StreetFood.ESQUITES -> Res.string.food_esquites
        StreetFood.MANGO_CHILE -> Res.string.food_mango_chile
        StreetFood.MANZANA -> Res.string.food_manzana
        StreetFood.PLATANO -> Res.string.food_platano
        StreetFood.NARANJA -> Res.string.food_naranja
    }
