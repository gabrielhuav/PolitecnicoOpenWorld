package ovh.gabrielhuav.pow

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.platform.binarioDebugDeIos
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterState
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterViewModel
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.startAiVsAi
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.startTeamBattle
import platform.Foundation.NSLog
import platform.Foundation.NSUserDefaults

/**
 * 🧪 La app jugando sola, para que `tools/ios_humo.sh` compruebe que no se cierra (en la Mac y en
 * GitHub Actions). Solo en un binario Debug y solo si se lanza con `-SF_AUTOJUEGO YES`; hace falta
 * además `-DEVELOPER_MODE YES`, para que jueguen todos los peleadores.
 *
 * Cada visita a la pelea recorre lo que alguna vez cerró la app en un iPhone (README for IAS/09 §14):
 * seis peleadores a la vez, remates, pausa y diálogo de salida, y volver al menú para entrar otra vez.
 * El autojuego de la propia app (Modo Desarrollador) no basta: corre acelerado y se salta los remates.
 */
internal class AutojuegoDePrueba private constructor() {

    private var siguiente = 0
    private var combates = 0

    /** Una visita completa a la pantalla de pelea. Al volver, toca salir al menú. */
    suspend fun visitar(motor: StreetFighterViewModel) {
        // Contra un jugador que no se mueve, la CPU gana pronto y también remata.
        val seis = elegir(motor, 6)
        motor.startTeamBattle(seis.take(3), seis.drop(3), SfCpuDifficulty.PESADILLA)
        esperarElFinal(motor, "3 contra 3")

        val (a, b) = elegir(motor, 2)
        motor.startAiVsAi(a, b)
        esperarElFinal(motor, "IA contra IA")

        motor.selectCharacter(a, b)
        esperar(motor) { !it.showRoundIntro }
        motor.togglePause()
        delay(1.seconds)
        motor.requestExit()
        delay(1.seconds)
        motor.backToCharacterSelect()
        delay(2.seconds)
        anotar("pausa y salida al selector")
    }

    private fun elegir(motor: StreetFighterViewModel, cuantos: Int): List<SfFighterId> {
        val roster = motor.selectableFighters()
        return List(cuantos) { roster[siguiente++ % roster.size] }
    }

    private suspend fun esperarElFinal(motor: StreetFighterViewModel, tipo: String) {
        esperar(motor) { it.showEndMenu }
        delay(2.seconds)
        combates++
        anotar("combate $combates terminado, $tipo")
    }

    // Con tope: si un combate se queda colgado no llegan más "combate terminado" y la prueba falla.
    private suspend fun esperar(motor: StreetFighterViewModel, condicion: (StreetFighterState) -> Boolean) {
        withTimeout(10.minutes) {
            while (!condicion(motor.state.value)) {
                delay(500.milliseconds)
                // Al volver de segundo plano la pelea espera en PAUSA a que alguien toque Continuar.
                if (motor.state.value.isPaused) motor.togglePause()
            }
        }
    }

    private fun anotar(que: String) = NSLog("POW-HUMO $que")

    companion object {
        /** `null` siempre que no se haya pedido: así se juega normalmente. */
        fun siSePidio(): AutojuegoDePrueba? =
            if (binarioDebugDeIos && NSUserDefaults.standardUserDefaults.boolForKey("SF_AUTOJUEGO")) AutojuegoDePrueba()
            else null
    }
}
