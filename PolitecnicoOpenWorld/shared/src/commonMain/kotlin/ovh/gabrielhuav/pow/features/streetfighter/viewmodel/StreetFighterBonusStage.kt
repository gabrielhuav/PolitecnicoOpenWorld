package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusRules
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusRun
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBox
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfConstants
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfDamage
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfDirection
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFireballs
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfHitSplash
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfHurtArea
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfSuperArt
import ovh.gabrielhuav.pow.domain.models.streetfighter.visual

// ────────────────────────────────────────────────────────────────────────────
// PARCIAL de StreetFighterViewModel: 🎁 BONUS STAGES (rondas de bonificación del arcade)
//
// La lógica del bonus (reloj, daño, nota) es PURA y vive en `domain/models/streetfighter/
// SfBonusRun.kt`; aquí solo se CONECTA al bucle de pelea existente:
//   • El `Sim` exige dos peleadores: el RIVAL queda como un peleador INERTE y OCULTO, clavado al
//     centro del blanco en cada tick (así el jugador se orienta hacia el blanco y el empuje de
//     peleadores lo vuelve un obstáculo sólido). No recibe daño: ver las guardas `bonusRun != null`
//     en StreetFighterCombate.kt (applyAttackHit/applyThrow/applyCounterThrow/applyPowerThrow).
//   • Los golpes y proyectiles del jugador se cruzan con la caja del BLANCO, no con el rival.
//   • La cámara es fija (ver updateCamera) y el reloj de ronda normal no corre.
//
// ⚠️ Son EXTENSIONES del VM, no miembros (ver 09 §0, el gotcha miembro-vs-extensión).
// `bonusRun != null` ⇔ hay un bonus en curso; `resetInternals()` lo pone en null.
// ────────────────────────────────────────────────────────────────────────────

/**
 * Arranca un bonus stage de [kind]. [base] = dificultad elegida del arcade (ajusta tiempo y vida del
 * blanco), [player] = peleador del jugador, [fromArcade] = viene del arcade (da recompensa y sigue
 * con la siguiente pelea) o es práctica suelta desde el menú.
 *
 * Si viene del arcade, quien llama debe haber fijado antes `bonusAfterStep` (la pelea ganada).
 */
fun StreetFighterViewModel.startBonusStage(
    kind: SfBonusKind,
    base: SfCpuDifficulty,
    player: SfFighterId,
    fromArcade: Boolean,
) {
    resetInternals() // también pone bonusRun = null
    val run = SfBonusRun.start(kind, base)
    bonusRun = run
    bonusSuperCarry = false
    bonusFinishedAtMs = -1L
    roundIntroUntilMs = 0L // sin banner "RONDA 1 / PELEA"
    val box = run.target.box
    val s0 = StreetFighterState()
    _state.value = s0.copy(
        // El rival oculto usa el MISMO id para no cargar un segundo atlas; nunca se dibuja.
        player = s0.player.copy(id = player, x = SfBonusRules.PLAYER_START_X, direction = SfDirection.RIGHT),
        cpu = s0.cpu.copy(id = player, x = box.x + box.width / 2f, direction = SfDirection.LEFT),
        inCharacterSelect = false,
        showRoundIntro = false,
        cameraX = SfBonusRules.CAMERA_X,
        cameraY = SfBonusRules.CAMERA_Y,
        // arcadeActive queda en false A PROPÓSITO: el checkpoint del arcade (con el bonus pendiente)
        // no debe sobrescribirse mientras se juega el bonus.
        // El fondo: desde el arcade, el mapa de la pelea ganada; en práctica, null (lo elige el menú).
        arcadeMapFile = if (fromArcade) arcadeMapCurrent else null,
        bonusStageActive = true,
        bonusVisual = run.visual(),
        bonusResult = null,
        bonusFromArcade = fromArcade,
    )
}

/**
 * Lo llama tick() justo después de armar el `Sim`. Fuera del bonus no hace nada. Avanza el reloj
 * con el `dt` del tick (no con un reloj absoluto: en pausa no hay ticks, así que no se gasta
 * tiempo) y deja el rival oculto clavado al blanco, sano y quieto.
 */
internal fun StreetFighterViewModel.tickBonusStage(sim: StreetFighterViewModel.Sim, dtMs: Long, now: Long) {
    val run = bonusRun ?: return
    // El rival oculto se estaciona donde diga la regla del bonus: en el centro de REPOSO del blanco (el
    // jugador se orienta hacia él y el empuje lo vuelve un obstáculo fijo) o, en la lluvia de exámenes,
    // junto al jugador y hacia el centro.
    sim.setFighter(
        1,
        sim.p1.copy(
            x = SfBonusRules.rivalParkX(run.kind, sim.p0.x),
            y = SfConstants.STAGE_FLOOR,
            velocityX = 0f,
            velocityY = 0f,
            slideVelocity = 0f,
            hitPoints = SfConstants.HEALTH_MAX_HIT_POINTS,
        ),
    )
    if (run.finished) {
        publishBonusResultOnce(run, now)
        return
    }
    val next = run.tick(dtMs)
    bonusRun = next
    if (next.finished) publishBonusResultOnce(next, now)
}

/** Publica el resultado una sola vez y anota CUÁNDO terminó (el costal se rompe a partir de ese instante). */
private fun StreetFighterViewModel.publishBonusResultOnce(run: SfBonusRun, now: Long) {
    if (_state.value.bonusResult != null) return
    bonusFinishedAtMs = now
    _state.value = _state.value.copy(bonusResult = run.result())
}

/**
 * Cruza el golpe del JUGADOR con el blanco (el equivalente de `updateAttackBoxCollided` contra un
 * peleador). Un solo daño por ataque: `attackStruck` se marca al conectar. El Súper Art no trae caja
 * de golpe y se auto-conecta, como en el combate normal (cubre todo el blanco o, en la lluvia, toda la
 * franja de hojas). Qué se golpea (el blanco o las hojas) lo decide `SfBonusRun.hitByAttack`.
 */
internal fun StreetFighterViewModel.bonusAttackCollided(sim: StreetFighterViewModel.Sim, idx: Int, now: Long) {
    val run = bonusRun ?: return
    if (idx != 0 || run.finished) return
    val attacker = sim.fighter(0)
    val meta = attackMeta[attacker.state] ?: return
    if (attacker.attackStruck) return
    val hit = frameDef(attacker).hit
    val attackBox = if (hit == null) {
        if (!SfSuperArt.canAutoConnect(attacker, sim.fighter(1), animOf(attacker).size)) return
        run.superBox()
    } else {
        if (hit[2] == 0 || hit[3] == 0) return
        SfBox.fromList(hit).toWorld(attacker.x, attacker.y, attacker.direction)
    }
    val updated = run.hitByAttack(attackBox, SfDamage.forAttack(attacker.state, meta.strength), now) ?: return
    // Punto del chispazo: centro de la zona donde la caja de golpe cruza el blanco (o de la caja misma).
    val t = if (run.kind == SfBonusKind.EXAMENES) attackBox else run.target.box
    val contactX = (maxOf(attackBox.x, t.x) + minOf(attackBox.x + attackBox.width, t.x + t.width)) / 2f
    val contactY = (maxOf(attackBox.y, t.y) + minOf(attackBox.y + attackBox.height, t.y + t.height)) / 2f
    sim.setFighter(
        0,
        attacker.copy(
            attackStruck = true,
            superMeter = chargeSuper(attacker, SfConstants.SUPER_METER_ON_HIT),
        ),
    )
    bonusRun = updated
    sim.splashes.add(
        SfHitSplash(x = contactX, y = contactY, playerId = 0, strength = meta.strength, animationTimerMs = now),
    )
    _soundEvents.tryEmit("${meta.strength.name.lowercase()}-${meta.type.name.lowercase()}-hit")
}

/** Mueve los proyectiles del jugador y los cruza con el blanco (nunca con el rival oculto). */
internal fun StreetFighterViewModel.bonusFireballs(sim: StreetFighterViewModel.Sim, now: Long, dt: Float) {
    SfFireballs.advance(
        sim.fireballs, now, dt, sim.camX, StreetFighterViewModel.MAX_FIREBALLS_TOTAL,
        hitArea = { fb ->
            val fbBox = fireballBox.toWorld(fb.x, fb.y, fb.direction)
            if (bonusRun?.hitByFireball(fbBox, fb.strength.damage, now) != null) SfHurtArea.BODY else null
        },
        onHit = { fb, _ ->
            val fbBox = fireballBox.toWorld(fb.x, fb.y, fb.direction)
            bonusRun = bonusRun?.let { it.hitByFireball(fbBox, fb.strength.damage, now) ?: it }
            sim.splashes.add(
                SfHitSplash(x = fb.x, y = fb.y, playerId = 0, strength = fb.strength, animationTimerMs = now),
            )
            _soundEvents.tryEmit("${fb.strength.name.lowercase()}-punch-hit")
        },
    )
}

/** SALTAR: sale del bonus sin recompensa (y sin tocar la racha de derrotas). */
fun StreetFighterViewModel.bonusSkip() {
    bonusSuperCarry = false
    exitBonus()
}

/**
 * CONTINUAR tras ver el resultado. Con nota S o A, y solo si viene del arcade, la siguiente pelea
 * empieza con el medidor de súper lleno (se decide aquí, no en el tick, para poder probarlo puro).
 */
fun StreetFighterViewModel.bonusContinue() {
    val grade = bonusRun?.result()?.grade
    bonusSuperCarry = _state.value.bonusFromArcade && grade != null && SfBonusRules.grantsFullSuper(grade)
    exitBonus()
}

/** Cierra el bonus: sigue con la pelea siguiente del arcade o vuelve al selector (práctica). */
private fun StreetFighterViewModel.exitBonus() {
    val fromArcade = _state.value.bonusFromArcade
    val afterStep = bonusAfterStep
    bonusRun = null
    if (fromArcade && afterStep > 0) {
        bonusAfterStep = 0
        // El bonus ya se jugó/saltó: el checkpoint deja de recordarlo (un solo write, entre pantallas).
        persistArcadeCheckpoint(afterStep + 1)
        startArcadeStep(afterStep + 1)
    } else {
        backToCharacterSelect()
    }
}
