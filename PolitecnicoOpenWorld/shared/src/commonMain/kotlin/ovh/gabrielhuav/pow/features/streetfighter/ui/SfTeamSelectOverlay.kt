package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfTeamBattle
import ovh.gabrielhuav.pow.shared.recursos.*

private val TeamGreen = FighterSelectPlayer
private val TeamRed = FighterSelectRival
private val TeamGold = FighterSelectGold

/**
 * 🆕 (2026-12-01) Selector de "3 golpes y a dormir" con el diseño de referencia: estandartes de
 * cada equipo, tres tarjetas grandes con marco dorado (verde J1, rojo CPU), franja de "orden de
 * entrada", VS al centro con la insignia 3 VS 3, la cuadrícula de retratos y botones con marco
 * (volver, dificultad, sortear y ¡a pelear!). Usa los mismos retratos ilustrados que el arcade:
 * nunca abre atlas de combate.
 */
@Composable
internal fun SfTeamSelectOverlay(
    fighters: List<SfFighterId>,
    previousMatch: SfTeamBattle?,
    previousDifficulty: SfCpuDifficulty,
    onStart: (List<SfFighterId>, List<SfFighterId>, SfCpuDifficulty) -> Unit,
    onBack: () -> Unit,
) {
    val roster = remember { SfArcadeLadder.participantes() }
    val available = remember(fighters) { fighters.toSet() }
    var player by remember(available) { mutableStateOf(previousMatch?.playerTeam.orEmpty().filter { it in available }) }
    var cpu by remember(available) { mutableStateOf(previousMatch?.cpuTeam.orEmpty().filter { it in available }) }
    var side by remember { mutableStateOf(0) }
    var difficulty by remember { mutableStateOf(previousDifficulty) }
    val atlas = rememberIllustratedRoster()
    val arena = rememberSelectorArena()
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF15366B), Color(0xFF080C1A))))) {
        arena?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        val wide = maxWidth > maxHeight
        val columns = if (wide) 12 else 6
        // Lo que sobra tras el título, los botones y los márgenes se reparte entre las cartas y la parrilla:
        // con un porcentaje fijo, "¡A PELEAR!" quedaba cortado en un iPhone SE (375 pt) y en Android.
        // Esa parte fija mide unos 224 dp en iOS y 238 en Android, donde la letra ocupa más alto.
        val filas = (roster.size + columns - 1) / columns
        val libre = (maxHeight - 240.dp).coerceAtLeast(0.dp)
        val cardHeight = if (wide) (libre * 0.53f).coerceIn(60.dp, 200.dp) else 120.dp
        val tileHeight = if (wide) (libre * 0.47f / filas).coerceIn(34.dp, 96.dp) else 62.dp
        Column(
            // Márgenes laterales de la zona segura: desde la 1.0.2 es la pantalla de entrada de
            // Titulación y en horizontal la Dynamic Island tapaba el panel J1 y la primera carta.
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TeamTitle(stringResource(Res.string.sf_team_title).uppercase())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TeamPanel(player, 0, side == 0, Modifier.weight(1f), cardHeight,
                    onSide = { side = 0 }, onRemove = { index -> player = player.filterIndexed { i, _ -> i != index }; side = 0 },
                    onRandom = { player = fighters.shuffled().take(SfTeamBattle.SIZE); side = 1 })
                VersusBadge(Modifier.padding(horizontal = 6.dp))
                TeamPanel(cpu, 1, side == 1, Modifier.weight(1f), cardHeight,
                    onSide = { side = 1 }, onRemove = { index -> cpu = cpu.filterIndexed { i, _ -> i != index }; side = 1 },
                    onRandom = { cpu = fighters.shuffled().take(SfTeamBattle.SIZE); side = if (player.size < 3) 0 else 1 })
            }
            Text(stringResource(if (side == 0) Res.string.sf_team_pick_player else Res.string.sf_team_pick_cpu),
                color = if (side == 0) TeamGreen else TeamRed, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xC8081122)).padding(horizontal = 8.dp, vertical = 1.dp))
            Column(
                Modifier.fillMaxWidth().background(Color(0xE0080C1D)).border(1.dp, TeamGold).padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                roster.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        row.forEach { id ->
                            TeamGridTile(
                                id = id, atlas = atlas, locked = id !in available,
                                playerSlot = player.indexOf(id), cpuSlot = cpu.indexOf(id),
                                modifier = Modifier.weight(1f).height(tileHeight),
                            ) {
                                if (side == 0 && id !in player && player.size < 3) {
                                    player = player + id
                                    if (player.size == 3 && cpu.size < 3) side = 1
                                } else if (side == 1 && id !in cpu && cpu.size < 3) cpu = cpu + id
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                // "Otros modos", como en Arcade: este selector es la entrada de Titulación y su
                // botón lleva al menú de modos (Arcade, Práctica, Multijugador…).
                SfBackButton(stringResource(Res.string.sf_other_modes), onBack, Modifier.weight(0.9f))
                DifficultyPicker(difficulty, { difficulty = it }, Modifier.weight(1.3f))
                SfSelectButton(stringResource(Res.string.sf_team_random_all).uppercase(), "🎲", {
                    player = fighters.shuffled().take(SfTeamBattle.SIZE)
                    cpu = fighters.shuffled().take(SfTeamBattle.SIZE)
                }, Modifier.weight(1.1f))
                val ready = SfTeamBattle.validTeam(player) && SfTeamBattle.validTeam(cpu)
                SfSelectButton(
                    stringResource(Res.string.sf_team_fight), "⚔", { onStart(player, cpu, difficulty) },
                    Modifier.weight(1.3f), accent = Color(0xFFFFE08A), enabled = ready, textColor = Color(0xFFFFF4D0),
                    fill = if (ready) Brush.verticalGradient(listOf(Color(0xFFE0243F), Color(0xFF7E0A1E)))
                    else Brush.verticalGradient(listOf(Color(0xFF3A3F4A), Color(0xFF22252C))),
                    fontSize = 20,
                )
            }
        }
    }
}

@Composable
private fun TeamTitle(text: String) {
    val shape = CutCornerShape(10.dp)
    Text(
        text, color = Color(0xFFFFE27A), fontSize = 20.sp, fontWeight = FontWeight.Black,
        fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, letterSpacing = 1.sp,
        modifier = Modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF02A1A08), Color(0xF00E0A16))))
            .border(2.dp, TeamGold, shape).padding(horizontal = 18.dp, vertical = 1.dp),
    )
}

@Composable
private fun VersusBadge(modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("VS", color = Color(0xFFFFD23F), fontSize = 34.sp, fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)
        val shape = CutCornerShape(6.dp)
        Column(
            Modifier.clip(shape).background(Color(0xE0151007)).border(1.dp, TeamGold, shape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("3 VS 3", color = TeamGold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text(stringResource(Res.string.sf_team_tag).uppercase(), color = Color.White, fontSize = 8.sp,
                fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TeamPanel(team: List<SfFighterId>, side: Int, active: Boolean, modifier: Modifier, cardHeight: Dp,
    onSide: () -> Unit, onRemove: (Int) -> Unit, onRandom: () -> Unit,
) {
    val color = if (side == 0) TeamGreen else TeamRed
    val dark = if (side == 0) Color(0xFF0C3A16) else Color(0xFF4A0A12)
    val panelShape = CutCornerShape(10.dp)
    Column(
        modifier.clip(panelShape)
            .background(Brush.verticalGradient(listOf(dark.copy(alpha = 0.92f), Color(0xE6080C1A))))
            .border(if (active) 3.dp else 2.dp, if (active) color else TeamGold, panelShape)
            .clickable(onClick = onSide).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (side == 0) Res.string.sf_team_player else Res.string.sf_team_cpu),
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f),
                maxLines = 1)
            SfSelectButton(stringResource(Res.string.sf_team_random), "🎲", onRandom, accent = color, fontSize = 11,
                minHeight = 28.dp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { index ->
                TeamCard(team.getOrNull(index), color, dark, Modifier.weight(1f).height(cardHeight)) {
                    if (team.getOrNull(index) != null) onRemove(index) else onSide()
                }
            }
        }
        Text(stringResource(Res.string.sf_team_order), color = TeamGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { index ->
                val chip = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
                Text("${index + 1}", textAlign = TextAlign.Center, color = Color.White, fontSize = 13.sp,
                    fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                    modifier = Modifier.weight(1f).clip(chip)
                        .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.85f), dark)))
                        .border(1.dp, TeamGold, chip).padding(vertical = 1.dp))
            }
        }
    }
}

@Composable
private fun TeamCard(id: SfFighterId?, color: Color, dark: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)
    Box(
        modifier.clip(shape).background(Brush.verticalGradient(listOf(dark, Color(0xFF0A1022))))
            .border(2.dp, if (id != null) TeamGold else color.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (id != null) {
            val portrait = rememberFighterIllustration(id)
            if (portrait != null) {
                Image(portrait, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.38f).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF0050810)))))
            BasicText(
                id.displayName.uppercase(),
                style = TextStyle(color = Color.White, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 14.sp),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 3.dp, vertical = 2.dp),
            )
        } else {
            Text("+", color = color.copy(alpha = 0.8f), fontSize = 28.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun TeamGridTile(id: SfFighterId, atlas: ImageBitmap?, locked: Boolean, playerSlot: Int, cpuSlot: Int,
    modifier: Modifier, onClick: () -> Unit,
) {
    val shape = CutCornerShape(4.dp)
    val edge = when {
        playerSlot >= 0 -> TeamGreen
        cpuSlot >= 0 -> TeamRed
        else -> TeamGold
    }
    Box(
        modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF244A85), Color(0xFF10182F))))
            .border(if (playerSlot >= 0 || cpuSlot >= 0) 2.dp else 1.dp, edge, shape)
            .clickable(enabled = !locked, role = Role.Button, onClick = onClick).padding(2.dp),
    ) {
        FighterSelectThumbnail(id, atlas, Modifier.fillMaxSize(),
            colorFilter = if (locked) ColorFilter.tint(Color(0xFF0B1224)) else null)
        if (locked) Text("?", Modifier.align(Alignment.Center), color = TeamGold, fontSize = 18.sp)
        if (playerSlot >= 0) SlotBadge("J1·${playerSlot + 1}", TeamGreen, Modifier.align(Alignment.BottomStart))
        if (cpuSlot >= 0) SlotBadge("CPU·${cpuSlot + 1}", TeamRed, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun SlotBadge(text: String, accent: Color, modifier: Modifier) {
    Text(text, modifier.clip(CutCornerShape(3.dp)).background(accent).padding(horizontal = 3.dp),
        color = Color(0xFF090D19), fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
}

@Composable
private fun DifficultyPicker(value: SfCpuDifficulty, onChange: (SfCpuDifficulty) -> Unit, modifier: Modifier) {
    val shape = CutCornerShape(8.dp)
    Row(
        modifier.heightIn(min = 44.dp).clip(shape).background(Color(0xF00A1226)).border(2.dp, TeamGold, shape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(Res.string.sf_team_difficulty), color = Color.White, fontSize = 11.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 2.dp))
        listOf(SfCpuDifficulty.BASICA, SfCpuDifficulty.NORMAL, SfCpuDifficulty.AVANZADA).forEach { option ->
            val label = when (option) {
                SfCpuDifficulty.BASICA -> Res.string.sf_team_easy
                SfCpuDifficulty.NORMAL -> Res.string.sf_team_medium
                else -> Res.string.sf_team_hard
            }
            val chosen = value == option
            val chip = CutCornerShape(5.dp)
            // Se encoge si no cabe: en un iPhone SE salía "Medi" y "Difíci".
            BasicText(stringResource(label), maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                style = TextStyle(
                    color = if (chosen) Color(0xFF241500) else Color.LightGray, textAlign = TextAlign.Center,
                    fontWeight = if (chosen) FontWeight.Black else FontWeight.Normal,
                ),
                modifier = Modifier.weight(1f).clip(chip)
                    .background(if (chosen) TeamGold else Color.Transparent)
                    .clickable(role = Role.Button) { onChange(option) }.padding(vertical = 6.dp))
        }
    }
}

@Composable
internal fun BoxScope.TeamBattleStatus(
    team: SfTeamBattle,
    showResult: Boolean,
    canTag: Boolean,
    onTag: () -> Unit,
) {
    val atlas = rememberIllustratedRoster()
    Column(Modifier.align(Alignment.TopCenter).padding(top = 58.dp)
        .background(Color(0xD9170F1C)).padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.sf_team_remaining, team.playerRemaining, team.cpuRemaining),
            color = TeamGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TeamHudPortraits(team.playerTeam, team.playerIndex, atlas, TeamGreen)
            TeamHudPortraits(team.cpuTeam, team.cpuIndex, atlas, TeamRed)
        }
        if (!showResult) {
            val shape = CutCornerShape(6.dp)
            Text(
                stringResource(Res.string.sf_team_tag),
                color = if (canTag) Color(0xFF132011) else Color.LightGray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp).clip(shape)
                    .background(if (canTag) TeamGreen else Color(0xFF303846))
                    .clickable(enabled = canTag, role = androidx.compose.ui.semantics.Role.Button, onClick = onTag)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
        if (showResult) Text(stringResource(if (team.winner == 0) Res.string.sf_team_win else Res.string.sf_team_lose),
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}


@Composable
private fun TeamHudPortraits(ids: List<SfFighterId>, active: Int, atlas: ImageBitmap?, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        ids.forEachIndexed { index, id ->
            FighterSelectThumbnail(
                id, atlas,
                Modifier.size(25.dp).alpha(if (index < active) 0.28f else 1f)
                    .border(if (index == active) 2.dp else 1.dp,
                        if (index == active) color else color.copy(alpha = 0.45f)),
            )
        }
    }
}
