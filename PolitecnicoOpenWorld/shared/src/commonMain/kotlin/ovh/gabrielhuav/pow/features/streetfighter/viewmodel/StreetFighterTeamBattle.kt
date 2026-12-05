package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfStageCatalog
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfTeamBattle

/** Modalidad offline independiente del arcade: los equipos se forman con peleadores disponibles. */
fun StreetFighterViewModel.startTeamBattle(
    playerTeam: List<SfFighterId>, cpuTeam: List<SfFighterId>,
    difficulty: SfCpuDifficulty = SfCpuDifficulty.NORMAL,
) {
    if (isOnline || !SfTeamBattle.validTeam(playerTeam) || !SfTeamBattle.validTeam(cpuTeam)) return
    val selectable = selectableFighters().toSet()
    if ((playerTeam + cpuTeam).any { it !in selectable }) return
    prepareTeamLeg(SfTeamBattle(playerTeam.toList(), cpuTeam.toList()), difficulty, first = true)
}

/** Reinicia relojes y entidades; únicamente el superviviente conserva vida y súper. */
internal fun StreetFighterViewModel.prepareTeamLeg(
    team: SfTeamBattle, difficulty: SfCpuDifficulty = _state.value.cpuDifficulty,
    first: Boolean = false,
) {
    if (team.finished) return
    val previous = _state.value
    val oldTeam = previous.teamBattle
    // El índice cambia al resolverse el KO, pero el peleador en pantalla aún es el saliente.
    val keepPlayer = !first && previous.winnerIndex == 0 && oldTeam != null
    val keepCpu = !first && previous.winnerIndex == 1 && oldTeam != null
    resetInternals()
    roundIntroUntilMs = StreetFighterViewModel.ROUND_INTRO_MS
    val base = StreetFighterState()
    val player = if (keepPlayer) base.player.copy(id = previous.player.id,
        hitPoints = previous.player.hitPoints.coerceAtLeast(1), superMeter = previous.player.superMeter,
        metamorphosed = previous.player.metamorphosed) else team.reserves[team.playerId]?.let {
        base.player.copy(id = it.id, hitPoints = it.hitPoints, superMeter = it.superMeter,
            metamorphosed = it.metamorphosed, dizzyMeter = it.dizzyMeter)
    } ?: base.player.copy(id = team.playerId)
    val cpu = if (keepCpu) base.cpu.copy(id = previous.cpu.id,
        hitPoints = previous.cpu.hitPoints.coerceAtLeast(1), superMeter = previous.cpu.superMeter,
        metamorphosed = previous.cpu.metamorphosed) else base.cpu.copy(id = team.cpuId)
    dispHp0 = player.hitPoints.toFloat()
    dispHp1 = cpu.hitPoints.toFloat()
    _state.value = base.copy(player = player, cpu = cpu,
        teamBattle = team.copy(nextTagAtMs = 0L), inCharacterSelect = false, showRoundIntro = true,
        roundNumber = team.leg, playerRoundWins = team.cpuIndex, cpuRoundWins = team.playerIndex,
        playerScore = if (first) 0 else previous.playerScore,
        cpuScore = if (first) 0 else previous.cpuScore,
        displayHp0 = player.hitPoints.toFloat(), displayHp1 = cpu.hitPoints.toFloat(),
        cpuDifficulty = difficulty,
        // 🆕 (2026-12-03) Mapa y luz al azar al empezar; el mismo durante todo el combate.
        arcadeMapFile = if (first) SfStageCatalog.randomMapFile() else previous.arcadeMapFile,
    )
}

/** Releva al activo durante el combate, sin reiniciar la ronda ni la CPU. */
fun StreetFighterViewModel.tagTeamFighter() {
    val fight = _state.value
    val team = fight.teamBattle ?: return
    val outgoing = fight.player
    val menuOrIntroOpen = fight.isPaused || fight.showEndMenu || fight.showRoundIntro || fight.inCharacterSelect
    val roundOver = roundResetAtMs > 0 || outgoing.hitPoints <= 0 || fight.cpu.hitPoints <= 0
    val busy = outgoing.metamorphosing || outgoing.state != SfFighterState.IDLE
    if (menuOrIntroOpen || roundOver || busy) return
    val next = team.tag(outgoing, gameNow)
    if (next === team) return
    val reserve = team.reserves[next.playerId]
    val fresh = StreetFighterState().player
    val incoming = fresh.copy(
        id = reserve?.id ?: next.playerId,
        x = outgoing.x,
        y = outgoing.y,
        direction = outgoing.direction,
        animationTimerMs = gameNow,
        hitPoints = reserve?.hitPoints ?: fresh.hitPoints,
        superMeter = reserve?.superMeter ?: 0,
        dizzyMeter = reserve?.dizzyMeter ?: 0,
        metamorphosed = reserve?.metamorphosed ?: false,
    )
    dispHp0 = incoming.hitPoints.toFloat()
    _state.value = fight.copy(player = incoming, teamBattle = next, displayHp0 = dispHp0)
}
