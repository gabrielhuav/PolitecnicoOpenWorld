package ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel

import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.zinterior_salon_empty
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ovh.gabrielhuav.pow.domain.models.zombie.Projectile
import ovh.gabrielhuav.pow.domain.models.zombie.SkillEffect
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieEntity
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieRoom
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieRoomCatalog
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieType
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import kotlin.math.abs
import kotlin.math.hypot
import ovh.gabrielhuav.pow.domain.models.survival.ZombieBiteRules

internal fun ZombieInteriorViewModel.tick() {
        val s = _state.value
        val now = System.currentTimeMillis()

        // El envío de posición va SIEMPRE primero (igual que antes).
        sendPlayerUpdate(now)

        // Pantallas bloqueantes / modo diseñador: no simular.
        if (s.showVictoryScreen || s.showWastedScreen || s.isExitingToWorld ||
            s.hasExitDialog || s.designerMode) {
            soundManager.stopWalk()
            soundManager.stopRun()
            return
        }

        when (s.playerAction) {
            PlayerAction.WALK -> { soundManager.playWalk(); soundManager.stopRun() }
            PlayerAction.RUN -> { soundManager.playRun(); soundManager.stopWalk() }
            else -> { soundManager.stopWalk(); soundManager.stopRun() }
        }

        val zombieNear = s.zombies.any { !it.isDying && hypot(it.x - s.playerX, it.y - s.playerY) < 300f }
        if (zombieNear && now - lastZombieSoundMs > 5000L) {
            soundManager.playVariant(SonidoMundo3d.ZOMBI_GEMIDO_1)
            lastZombieSoundMs = now
        }

        if (isMultiplayer) tickOnline(s, now) else tickOffline(s, now)
    }

/**
 * ¿Cae una mordida de contacto ahora? Un solo cooldown global ([ZOMBIE_DAMAGE_COOLDOWN_MS]) sin importar cuántos zombis
 * rodeen al jugador, y el primer contacto de cada encuentro espera el aviso previo de [ZombieBiteRules].
 */
internal fun ZombieInteriorViewModel.contactBiteLands(now: Long, inContact: Boolean): Boolean {
    if (!inContact) return false
    if (ZombieBiteRules.startsNewContact(now - lastContactMs)) biteReadyAtMs = now + ZombieBiteRules.WINDUP_MS
    lastContactMs = now
    if (!ZombieBiteRules.canBite(now, biteReadyAtMs, lastBiteMs, ZOMBIE_DAMAGE_COOLDOWN_MS)) return false
    lastBiteMs = now
    soundManager.playVariant(SonidoMundo3d.ZOMBI_ATAQUE_1)
    if (_state.value.selectedSkin == PlayerSkin.robot) soundManager.playEffect(SonidoMundo3d.COMBATE_ROBOT_DOLOR)
    return true
}

internal fun ZombieInteriorViewModel.tickOffline(s: ZombieGameState, now: Long) {
        val room = ZombieRoomCatalog.rooms[s.currentRoomIndex]

        val stillActive = if (s.activeEffects.isEmpty()) s.activeEffects
                          else s.activeEffects.filter { it.expiresAtMs > now }
        val effectsChanged = stillActive.size != s.activeEffects.size

        val speedFactor = if (stillActive.isEmpty()) 1f else run {
            var f = 1f
            if (stillActive.any { it.effect == SkillEffect.RELOJ_ARENA }) f *= SLOW_ZOMBIE_FACTOR
            if (stillActive.any { it.effect == SkillEffect.ADRENALINA_ZOMBI }) f *= FAST_ZOMBIE_FACTOR
            f
        }
        val dmgFactor = if (stillActive.isEmpty()) 1f else run {
            var f = 1f
            if (stillActive.any { it.effect == SkillEffect.FURIA_ZOMBI }) f *= ZOMBIE_DMG_FURY_FACTOR
            if (stillActive.any { it.effect == SkillEffect.DEBILIDAD_ZOMBI }) f *= ZOMBIE_DMG_WEAK_FACTOR
            f
        }

        var newHealth = s.playerHealth
        var pulse = s.damagePulseTrigger

        var workingZombies = s.zombies.map { z ->
            if (z.isDying) return@map z
            moveZombie(z, s.playerX, s.playerY, now, room, speedFactor)
        }
        // h27: una sola mordida a la vez (sin sumar por zombi) y con aviso previo al primer contacto.
        val contactNow = workingZombies.any { !it.isDying && hypot(it.x - s.playerX, it.y - s.playerY) <= CONTACT_DIST }
        if (contactBiteLands(now, contactNow)) {
            newHealth -= ZOMBIE_DAMAGE * dmgFactor
            pulse += 1
        }

        val deadZombieIds = mutableListOf<String>()
        val survivingProjectiles = mutableListOf<Projectile>()
        // 🆕 Los proyectiles también pueden pegarle a los NPCs AMBIENTALES (paridad con el
        // exterior, 2026-07-11); los de MISIÓN (m2rumor_/m2cop_) son inmunes. Esta lista con
        // el daño aplicado sustituye a s.ambientNpcs en TODO el resto del tick.
        var workingAmbient = s.ambientNpcs
        for (p in s.projectiles) {
            if (now - p.bornAtMs > PROJECTILE_LIFETIME_MS) continue
            val nx = p.x + p.dirX * PROJECTILE_SPEED
            val ny = p.y + p.dirY * PROJECTILE_SPEED
            if (nx < 0f || ny < 0f || nx > room.worldWidth || ny > room.worldHeight) continue
            // La bala RESPETA la matriz de colisiones: si el siguiente punto cae en PARED, se detiene
            // ahí (no atraviesa muros ni mata zombis al otro lado), igual que el movimiento.
            if (!isWalkable(nx, ny)) continue
            val hit = workingZombies.firstOrNull {
                !it.isDying && hypot(it.x - nx, it.y - ny) <= PROJECTILE_HIT_RADIUS
            }
            val hitNpc = if (hit == null) workingAmbient.firstOrNull {
                !it.isDying && !it.isMissionNpc() && hypot(it.x - nx, it.y - ny) <= PROJECTILE_HIT_RADIUS
            } else null
            if (hit != null) {
                val newHp = hit.health - PROJECTILE_DAMAGE * playerDamageFactor()
                // Knockback en la dirección de viaje del proyectil (desde su origen).
                val (kx, ky) = knockbackZombie(hit.x, hit.y, p.x, p.y, room, PROJECTILE_KNOCKBACK)
                workingZombies = workingZombies.map { z ->
                    if (z.id == hit.id) {
                        if (newHp <= 0f) { deadZombieIds.add(z.id); z.copy(health = 0f, isDying = true, x = kx, y = ky) }
                        else z.copy(health = newHp, x = kx, y = ky)
                    } else z
                }
            } else if (hitNpc != null) {
                val newHp = hitNpc.health - PROJECTILE_DAMAGE * playerDamageFactor()
                val (kx, ky) = knockbackZombie(hitNpc.x, hitNpc.y, p.x, p.y, room, PROJECTILE_KNOCKBACK)
                workingAmbient = workingAmbient.map { n ->
                    when {
                        n.id != hitNpc.id -> n
                        newHp <= 0f -> n.copy(
                            health = 0f, isDying = true, dyingSinceMs = now, x = kx, y = ky,
                            speechRes = null, partnerId = null, mode = AmbientMode.WANDER
                        )
                        else -> n.copy(health = newHp, x = kx, y = ky, fleeUntilMs = now + AMBIENT_FLEE_MS)
                    }
                }
            } else survivingProjectiles.add(p.copy(x = nx, y = ny))
        }

        if (newHealth <= 0f) { triggerWastedSequence(); return }

        val nearItem = s.items.firstOrNull {
            !it.collected && hypot(it.x - s.playerX, it.y - s.playerY) <= ITEM_PICKUP_DIST
        }
        // PUZZLE de llaves (ENCB_lab1): ¿el jugador está SOBRE una llave?
        val nearKey = s.keys.firstOrNull {
            hypot(it.x - s.playerX, it.y - s.playerY) <= ITEM_PICKUP_DIST
        }

        // MISIÓN 2 · FASE 1 "ESCONDERSE" (lobby): los policías m2cop_* viven dentro de
        // ambientNpcs pero se simulan APARTE (patrulla + barridos hacia el jugador); los
        // estudiantes siguen con su vida universitaria normal.
        val m2c = ovh.gabrielhuav.pow.domain.models.campaign.mission2.Mission2
        val hideCops0 = if (s.mission2HideActive)
            workingAmbient.filter { it.id.startsWith(M2COP_PREFIX) } else emptyList()
        var students0 = if (hideCops0.isEmpty()) workingAmbient
            else workingAmbient.filterNot { it.id.startsWith(M2COP_PREFIX) }

        // Si la fase RUMOR está armada, aseguramos que los dos estudiantes estén instanciados.
        if (mission2RumorArmed && room.id == ZombieRoomCatalog.LOBBY_ID && !isMultiplayer) {
            val hasRumor = students0.any { it.id.startsWith("m2rumor_") }
            if (!hasRumor) {
                students0 = students0.filterNot { it.id.startsWith("m2rumor_") } + spawnMission2RumorStudents(room)
            }
        }

        var hideCops = hideCops0
        var hideFailed = s.mission2HideFailed
        var hideCompleted = s.mission2HideCompleted
        var hideRemaining: Int? = s.mission2HideRemainingSec
        if (s.mission2HideActive && !hideFailed && !hideCompleted) {
            val elapsed = now - mission2HideStartMs
            if (elapsed >= m2c.HIDE_DURATION_MS) {
                // Se RINDIERON: corren a la puerta y desaparecen (reusa la evacuación). Cuando
                // sale el último, la fase queda CUMPLIDA (ZombieGameScreen avisa al mundo).
                // 🆕 2026-07-12: el countdown se OCULTA ya (null, no 0): mientras evacúan se
                // quedaba pegado el mensaje "aguanta 0 s sin que te vean".
                // 🆕 2026-07-13: TOPE de la retirada — un policía atorado contra una colisión
                // (autos del lobby) dejaba la fase SIN completar para siempre; pasado el tope,
                // los rezagados desaparecen y la fase cumple igual.
                hideCops = if (elapsed >= m2c.HIDE_DURATION_MS + m2c.HIDE_EVAC_TIMEOUT_MS)
                    emptyList()
                else
                    evacuateAmbientNpcs(hideCops0, room)
                hideRemaining = null
                if (hideCops.isEmpty()) hideCompleted = true
            } else if (hideCops0.isNotEmpty()) {
                hideCops = stepMission2HideCops(hideCops0, room, s.playerX, s.playerY, now)
                hideRemaining = (((m2c.HIDE_DURATION_MS - elapsed) / 1000L) + 1L).toInt()
                // ¿Te está VIENDO alguno? Sostenido HIDE_DETECT_MS → te reconoció (fallo).
                val nearest = hideCops.minOf { hypot(it.x - s.playerX, it.y - s.playerY) }
                if (nearest < m2c.HIDE_DETECT_PX) {
                    if (mission2HideDetectSinceMs == 0L) mission2HideDetectSinceMs = now
                    if (now - mission2HideDetectSinceMs > m2c.HIDE_DETECT_MS) hideFailed = true
                } else {
                    mission2HideDetectSinceMs = 0L
                }
            }
        }

        // Lógica de avance de la conversación del rumor de la Misión 2 en interiores.
        var rumorSpeaker: String? = s.storyConvoSpeaker
        var rumorText: String? = s.storyConvoText
        var rumorCompleted = s.mission2RumorCompleted
        if (mission2RumorArmed && room.id == ZombieRoomCatalog.LOBBY_ID && !isMultiplayer) {
            val cx = room.worldWidth * 0.5f
            val cy = room.worldHeight * 0.5f
            val dist = hypot(s.playerX - cx, s.playerY - cy)
            if (dist <= 180f) {
                if (mission2ConvoNextMs == 0L || now >= mission2ConvoNextMs) {
                    if (mission2ConvoIndex >= m2c.RUMOR_LINES.size) {
                        rumorSpeaker = null
                        rumorText = null
                        rumorCompleted = true
                    } else {
                        val (speaker, text) = m2c.RUMOR_LINES[mission2ConvoIndex]
                        rumorSpeaker = speaker
                        rumorText = text
                        mission2ConvoIndex++
                        mission2ConvoNextMs = now + m2c.CONVO_LINE_MS
                    }
                }
            } else {
                rumorSpeaker = null
                rumorText = null
                mission2ConvoNextMs = 0L
            }
        }

        // MISIÓN 2 · SALÓN DE LA MOCHILA: tras la lata apestosa los alumnos EVACÚAN (corren a la
        // puerta y desaparecen); con el salón vacío APARECE la mochila junto al escritorio.
        val inM2Salon = room.id == ZombieRoomCatalog.ESCOM_SALON_M2_ID
        
        // Separamos los NPCs del rumor para que no se muevan ni platiquen otras cosas
        val rumorNpcs = students0.filter { it.id.startsWith("m2rumor_") }
        val otherStudents = students0.filterNot { it.id.startsWith("m2rumor_") }

        val steppedAmbient = (if (inM2Salon && s.mission2StinkThrown)
            evacuateAmbientNpcs(students0, room)
        else
            stepAmbientNpcs(otherStudents, room, now) + rumorNpcs) + hideCops

        val spawnBackpack = inM2Salon && s.mission2StinkThrown && steppedAmbient.isEmpty() &&
            s.mission2BackpackX == null && !s.mission2BackpackTaken
        // La mochila queda en el suelo del pasillo (celda libre y alcanzable de la matriz, con las 8 vecinas libres), como un
        // objeto suelto de Zomboid, y no dentro de un pupitre (antes en 0,50 x 0,42 caía en una celda bloqueada).
        val bpX = if (spawnBackpack) room.worldWidth * M2_BACKPACK_X_FRAC else s.mission2BackpackX
        val bpY = if (spawnBackpack) room.worldHeight * M2_BACKPACK_Y_FRAC else s.mission2BackpackY
        val bpNear = bpX != null && bpY != null && !s.mission2BackpackTaken &&
            hypot(bpX - s.playerX, bpY - s.playerY) <= ITEM_PICKUP_DIST * 1.6f
 
        // MISIÓN 3 · asalto ENCB: ¿el jugador está sobre la EVIDENCIA 🧪 (encb_lab1)?
        val evX = s.mission3EvidenceX
        val evY = s.mission3EvidenceY
        val evNear = evX != null && evY != null && !s.mission3EvidenceTaken &&
            hypot(evX - s.playerX, evY - s.playerY) <= ITEM_PICKUP_DIST * 1.6f
 
        _state.update {
            it.copy(
                zombies = workingZombies,
                projectiles = survivingProjectiles,
                playerHealth = newHealth.coerceIn(0f, 100f),
                damagePulseTrigger = pulse,
                zombiesRemaining = workingZombies.count { z -> !z.isDying },
                nearbyItemId = nearItem?.id,
                nearbyKeyId = nearKey?.id,
                activeEffects = if (effectsChanged) stillActive else it.activeEffects,
                ambientNpcs = if (hideFailed) steppedAmbient.filterNot { n ->
                    n.id.startsWith(M2COP_PREFIX) } else steppedAmbient,
                // MISIÓN 2 · fase ESCONDERSE: desenlace (los flags los consume ZombieGameScreen).
                mission2HideActive = it.mission2HideActive && !hideCompleted && !hideFailed,
                mission2HideRemainingSec = if (hideCompleted || hideFailed) null else hideRemaining,
                mission2HideCompleted = hideCompleted,
                mission2HideFailed = hideFailed,
                mission2BackpackX = bpX,
                mission2BackpackY = bpY,
                mission2BackpackNearby = bpNear,
                mission3EvidenceNearby = evNear,
                storyConvoSpeaker = rumorSpeaker,
                storyConvoText = rumorText,
                mission2RumorCompleted = rumorCompleted
            )
        }
        if (spawnBackpack) {
            soundManager.playItem()
            showKeyRes(Res.string.zinterior_salon_empty)
        }

        if (deadZombieIds.isNotEmpty()) soundManager.playVariant(SonidoMundo3d.ZOMBI_CAE_1)
        deadZombieIds.forEach { id ->
            val deadZombie = workingZombies.firstOrNull { it.id == id }
            if (deadZombie != null) {
                viewModelScope.launch { delay(1000L); onZombieDeath(deadZombie) }
            }
        }
    }

internal fun ZombieInteriorViewModel.tickOnline(s: ZombieGameState, now: Long) {
        val room = ZombieRoomCatalog.rooms[s.currentRoomIndex]

        val stillActive = if (s.activeEffects.isEmpty()) s.activeEffects
                          else s.activeEffects.filter { it.expiresAtMs > now }
        val effectsChanged = stillActive.size != s.activeEffects.size
        val dmgFactor = if (stillActive.isEmpty()) 1f else run {
            var f = 1f
            if (stillActive.any { it.effect == SkillEffect.FURIA_ZOMBI }) f *= ZOMBIE_DMG_FURY_FACTOR
            if (stillActive.any { it.effect == SkillEffect.DEBILIDAD_ZOMBI }) f *= ZOMBIE_DMG_WEAK_FACTOR
            f
        }

        var newHealth = s.playerHealth
        var pulse = s.damagePulseTrigger

        // Proyectiles: al impactar a un zombi del servidor, PEDIMOS daño.
        val survivingProjectiles = mutableListOf<Projectile>()
        for (p in s.projectiles) {
            if (now - p.bornAtMs > PROJECTILE_LIFETIME_MS) continue
            val nx = p.x + p.dirX * PROJECTILE_SPEED
            val ny = p.y + p.dirY * PROJECTILE_SPEED
            if (nx < 0f || ny < 0f || nx > room.worldWidth || ny > room.worldHeight) continue
            // La bala RESPETA la matriz de colisiones (no atraviesa paredes).
            if (!isWalkable(nx, ny)) continue
            val hit = s.zombies.firstOrNull {
                !it.isDying && hypot(it.x - nx, it.y - ny) <= PROJECTILE_HIT_RADIUS
            }
            if (hit != null) {
                sendZombieDamage(hit.id, PROJECTILE_DAMAGE * playerDamageFactor())
                // proyectil consumido
            } else survivingProjectiles.add(p.copy(x = nx, y = ny))
        }

        // Daño de contacto al jugador local (su vida sigue siendo local).
        val contactNow = s.zombies.any { !it.isDying && hypot(it.x - s.playerX, it.y - s.playerY) <= CONTACT_DIST }
        if (contactBiteLands(now, contactNow)) {
            newHealth -= ZOMBIE_DAMAGE * dmgFactor
            pulse += 1
        }

        if (newHealth <= 0f) { triggerWastedSequence(); return }

        // Regeneración gradual de vida en el lobby (zona segura).
        if (room.id == ZombieRoomCatalog.LOBBY_ID && newHealth < 100f) {
            newHealth = (newHealth + LOBBY_REGEN_PER_TICK).coerceAtMost(100f)
        }

        val nearItem = s.items.firstOrNull {
            hypot(it.x - s.playerX, it.y - s.playerY) <= ITEM_PICKUP_DIST
        }

        // NO tocar zombies/items: son autoritativos del servidor.
        _state.update {
            it.copy(
                projectiles = survivingProjectiles,
                playerHealth = newHealth.coerceIn(0f, 100f),
                damagePulseTrigger = pulse,
                nearbyItemId = nearItem?.id,
                activeEffects = if (effectsChanged) stillActive else it.activeEffects
            )
        }
    }

internal fun ZombieInteriorViewModel.moveZombie(
        z: ZombieEntity, px: Float, py: Float, now: Long,
        room: ZombieRoom, speedFactor: Float
    ): ZombieEntity {
        val dx = px - z.x
        val dy = py - z.y
        val dist = hypot(dx, dy)
        val (nx, ny) = if (dist > 0.01f) (dx / dist) to (dy / dist) else 0f to 0f
        val step = if (dist > CONTACT_DIST * 0.7f) ZOMBIE_SPEED * speedFactor else 0f

        val targetX = (z.x + nx * step).coerceIn(ZOMBIE_RADIUS, room.worldWidth - ZOMBIE_RADIUS)
        val targetY = (z.y + ny * step).coerceIn(ZOMBIE_RADIUS, room.worldHeight - ZOMBIE_RADIUS)

        var rx = z.x; var ry = z.y
        when {
            !room.isBlockedPixel(targetX, targetY) -> { rx = targetX; ry = targetY }
            !room.isBlockedPixel(targetX, z.y) -> rx = targetX
            !room.isBlockedPixel(z.x, targetY) -> ry = targetY
        }

        val isStalker = z.type == ZombieType.STALKER
        val shouldAttack = isStalker && dist < STALKER_ATTACK_DIST

        var nextFrame = z.frameIndex
        if (shouldAttack != z.isAttacking) nextFrame = 0

        val frameCount = when {
            isStalker && shouldAttack -> STALKER_ATTACK_FRAME_COUNT
            isStalker -> STALKER_WALK_FRAME_COUNT
            else -> ZOMBIE_FRAME_COUNT
        }

        val advance = now - z.lastFrameAdvanceMs >= ZOMBIE_FRAME_INTERVAL_MS
        return z.copy(
            x = rx, y = ry,
            facingRight = if (abs(nx) > 0.01f) nx >= 0f else z.facingRight,
            frameIndex = if (advance) (nextFrame + 1) % frameCount else nextFrame,
            lastFrameAdvanceMs = if (advance) now else z.lastFrameAdvanceMs,
            isAttacking = shouldAttack
        )
    }

internal fun ZombieInteriorViewModel.knockbackZombie(
        zx: Float, zy: Float, fromX: Float, fromY: Float, room: ZombieRoom, dist: Float
    ): Pair<Float, Float> {
        val dx = zx - fromX; val dy = zy - fromY
        val d = hypot(dx, dy)
        if (d < 0.01f) return zx to zy
        val nx = dx / d; val ny = dy / d
        val tx = (zx + nx * dist).coerceIn(ZOMBIE_RADIUS, room.worldWidth - ZOMBIE_RADIUS)
        val ty = (zy + ny * dist).coerceIn(ZOMBIE_RADIUS, room.worldHeight - ZOMBIE_RADIUS)
        return when {
            !room.isBlockedPixel(tx, ty) -> tx to ty
            !room.isBlockedPixel(tx, zy) -> tx to zy
            !room.isBlockedPixel(zx, ty) -> zx to ty
            else -> zx to zy
        }
    }
