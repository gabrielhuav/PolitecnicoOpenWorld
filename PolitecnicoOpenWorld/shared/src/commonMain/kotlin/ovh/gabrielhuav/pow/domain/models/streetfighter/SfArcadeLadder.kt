package ovh.gabrielhuav.pow.domain.models.streetfighter

import ovh.gabrielhuav.pow.domain.platform.PowPlataforma
import ovh.gabrielhuav.pow.domain.platform.plataformaActual
import ovh.gabrielhuav.pow.domain.platform.seEnsenaEn
import kotlin.random.Random

/**
 * ESCALERA del MODO ARCADE (TITULACIÓN POR COMBATE, versión POW). DATA-DRIVEN: dado el peleador que
 * ELIGIÓ el jugador (uno de los 3 estudiantes ESCOM, que YA NO son enemigos), devuelve la
 * secuencia ORDENADA de rivales + el mapa por escalón. Aislado y puro (sin Android).
 * Ver README for IAS/DISENO_ARCADE_SF_POW.md.
 *
 * Escalera de Android (21 peleas). En iOS se omite el paramédico y quedan 20:
 *   1     : PARAMEDICO_CRUZ_ROJA (solo en Android)
 *   2-4   : PAPARAZZI_1, PAPARAZZI_5, SENOR_TIENDA (orden ALEATORIO)
 *   5-6   : REY_GRUPERO, PRANKEDY (orden ALEATORIO) — 2 peleas
 *   7-10  : POLICIA_CDMX_HOMBRE, POLICIA_CDMX (mujer), POLICIA_GRANADERO_HOMBRE,
 *           POLICIA_GRANADERO_MUJER (orden FIJO)
 *   11-13 : CHARRO_NEGRO, LA_LLORONA, LA_PLANCHADA (orden ALEATORIO)
 *   14-18 : rivales adicionales
 *   19    : LA_TZITZIMIME (jefe)
 *   20    : LA_PRESIDENTA (jefe)
 *   21    : YOALLI_EHECATL (FINAL; a ≤1/4 de vida se metamorfosea en La Presidenta — 2ª vida)
 *
 * Los escenarios se sortean por ciclos sin repeticiones; la dificultad determina la iluminación.
 */
object SfArcadeLadder {

    // Fallbacks legacy (sesión guardada vieja / tests)
    const val MAP_FIRST = "fondo_queso_ipn_anim.webp"
    const val MAP_FINAL = "fondo_zocalo_anim.webp"

    /** Los tres estudiantes desbloqueados de arranque (NO son enemigos). */
    val STARTERS = listOf(
        SfFighterId.ESCOMBOY, SfFighterId.ESCOMGIRL, SfFighterId.ROBOT,
    )

    val SELECTOR_ROSTER = listOf(
        SfFighterId.ESCOMBOY, SfFighterId.ESCOMGIRL, SfFighterId.ROBOT,
        SfFighterId.PARAMEDICO_CRUZ_ROJA, SfFighterId.PAPARAZZI_1, SfFighterId.PAPARAZZI_5,
        SfFighterId.SENOR_TIENDA, SfFighterId.REY_GRUPERO, SfFighterId.PRANKEDY,
        SfFighterId.POLICIA_CDMX_HOMBRE, SfFighterId.TITAN_BIENESTAR, SfFighterId.MILITAR_FUTURISTA,
        SfFighterId.POLICIA_CDMX, SfFighterId.POLICIA_GRANADERO_HOMBRE, SfFighterId.POLICIA_GRANADERO_MUJER,
        SfFighterId.CHARRO_NEGRO, SfFighterId.LA_LLORONA, SfFighterId.LA_PLANCHADA,
        SfFighterId.LA_TZITZIMIME, SfFighterId.YOALLI_EHECATL, SfFighterId.LA_PRESIDENTA,
        SfFighterId.ALEXIS_SYNTAXIS, SfFighterId.ESPIA_ASIATICA, SfFighterId.CUAUHTLI,
    )

    val ALL_PARTICIPANTS = SELECTOR_ROSTER

    // Estos rivales entran antes de los tres jefes finales, también en campañas guardadas.
    val ADDITIONAL_RIVALS = listOf(
        SfFighterId.ALEXIS_SYNTAXIS, SfFighterId.TITAN_BIENESTAR, SfFighterId.MILITAR_FUTURISTA,
        SfFighterId.ESPIA_ASIATICA, SfFighterId.CUAUHTLI,
    )

    val STARTER_NAMES = STARTERS.map { it.name }.toSet()
    val FORMER_DEFAULT_NAMES = ADDITIONAL_RIVALS.map { it.name }.toSet()

    /**
     * Los participantes que [plataforma] enseña: [ALL_PARTICIPANTS] sin los ocultos de esa plataforma
     * (en iOS, los paramédicos; ver `peleadoresOcultosEn`). Es lo que leen el selector, los candados
     * y los bots.
     */
    fun participantes(plataforma: PowPlataforma = plataformaActual): List<SfFighterId> =
        SELECTOR_ROSTER.filter { it.seEnsenaEn(plataforma) }

    /**
     * 🍏 Mapas (con la iluminación de [difficulty]) de los rivales que [plataforma] no enseña. Se
     * desbloquean al ganar la primera pelea para conservar acceso a la Facultad de Medicina en
     * iOS aunque el paramédico no participe. Vacío en Android.
     */
    internal fun mapasDeRivalesOcultos(
        difficulty: SfCpuDifficulty,
        plataforma: PowPlataforma = plataformaActual,
    ): List<String> = ALL_PARTICIPANTS
        .filter { !it.seEnsenaEn(plataforma) }
        .map { SfStageCatalog.mapForRival(it, difficulty) }
        .distinct()

    /** Un escalón: rival, mapa (null = conservar el anterior), si es jefe y si es el FINAL. */
    data class Step(
        val index: Int,               // 1..TOTAL (para HUD "PELEA N / T")
        val rival: SfFighterId,
        val mapFile: String?,         // null = TBD (el VM conserva el mapa vigente)
        val isBoss: Boolean = false,  // jefes (Tzitzímime/Yoalli/Presidenta) → dificultad tope
        val isFinal: Boolean = false, // Yoalli Ehécatl → PESADILLA + banner especial
        /** 🍏 Mapas que también se desbloquean al ganar este escalón (ver [mapasDeRivalesOcultos]). */
        val extraMaps: List<String> = emptyList(),
    )

    /** Total de peleas (21). */
    const val TOTAL_FIGHTS = 21

    /**
     * Dificultad real de la IA de una pelea del arcade.
     *
     * 🆕 (2026-07-25, rebalance pedido por el dueño) La IA juega **un escalón POR ENCIMA de la
     * etiqueta elegida** (así "Fácil" ya no es trivial — usaba BASICA, que reacciona en ~1 s) y
     * **sube con el avance** (antes casi no cambiaba: solo los jefes subían). Curva:
     *  - peleas 1-4  : +1  (Fácil→NORMAL, Medio→AVANZADA, Difícil→PESADILLA)
     *  - peleas 5-9  : +1
     *  - peleas 10-18: +2
     *  - jefes 19-20 : +2
     *  - FINAL 21    : +3 (tope PESADILLA)
     * La ILUMINACIÓN del mapa sigue usando la dificultad ELEGIDA (SfStageCatalog.
     * lightingForArcadeDifficulty), así que este bump NO cambia día/noche/apocalipsis.
     */
    fun difficultyForStep(base: SfCpuDifficulty, step: Step): SfCpuDifficulty {
        val increments = when {
            step.isFinal -> 3
            step.isBoss -> 2
            step.index >= 10 -> 2
            step.index >= 5 -> 1
            else -> 1
        }
        val difficulties = SfCpuDifficulty.entries
        return difficulties[(base.ordinal + increments).coerceAtMost(difficulties.lastIndex)]
    }

    /**
     * Intensidad adicional de la IA (acelera reacción, presión y combos), de la primera pelea a
     * la final. 🆕 (2026-07-25) Arranca en 35 % (antes 20 %) para que las primeras peleas ya no
     * se sientan lentas; llega a 100 % en la final.
     */
    fun intensityForStep(index: Int, total: Int): Float =
        if (total <= 1) 1f else 0.35f + 0.65f * (index - 1).toFloat() / (total - 1)

    /**
     * Arma la secuencia de escalones para el `player` elegido.
     * @param difficulty Fácil/Medio/Difícil → ilumina los escenarios de la escalera (día/noche/apocalipsis).
     * @param rng inyectable para tests.
     * @param plataforma quita a los rivales que esa plataforma no enseña (iOS: el paramédico de la
     *   primera pelea en Android). Los tres jefes finales se mantienen en ambas plataformas.
     */
    fun build(
        @Suppress("UNUSED_PARAMETER") player: SfFighterId,
        difficulty: SfCpuDifficulty = SfCpuDifficulty.NORMAL,
        rng: Random = Random.Default,
        plataforma: PowPlataforma = plataformaActual,
    ): List<Step> {
        val rivals = mutableListOf<SfFighterId>()

        rivals += SfFighterId.PARAMEDICO_CRUZ_ROJA                                    // 1
        rivals += listOf(                                                             // 2-4
            SfFighterId.PAPARAZZI_1, SfFighterId.PAPARAZZI_5, SfFighterId.SENOR_TIENDA,
        ).shuffled(rng)
        rivals += listOf(SfFighterId.REY_GRUPERO, SfFighterId.PRANKEDY).shuffled(rng) // 5-6
        rivals += listOf(                                                             // 7-10
            SfFighterId.POLICIA_CDMX_HOMBRE, SfFighterId.POLICIA_CDMX,
            SfFighterId.POLICIA_GRANADERO_HOMBRE, SfFighterId.POLICIA_GRANADERO_MUJER,
        )
        rivals += listOf(
            SfFighterId.CHARRO_NEGRO, SfFighterId.LA_LLORONA, SfFighterId.LA_PLANCHADA,
        ).shuffled(rng) // 11-13
        rivals += ADDITIONAL_RIVALS
        rivals += SfFighterId.LA_TZITZIMIME  // 19
        // 🆕 (2026-07-25, decisión del dueño) Orden invertido de los 2 jefes finales: primero
        // LA PRESIDENTA y el jefe FINAL es YOALLI EHÉCATL, que a ≤1/4 de vida se
        // METAMORFOSEA en La Presidenta (segunda vida) — la dirección inversa a la de antes.
        rivals += SfFighterId.LA_PRESIDENTA  // 20
        rivals += SfFighterId.YOALLI_EHECATL // 21 (FINAL; se transforma en La Presidenta)
        rivals.removeAll { !it.seEnsenaEn(plataforma) }

        val total = rivals.size
        // 🆕 (2026-12-03) Mapa AL AZAR por pelea (sin repetir escenario); la luz sigue la dificultad.
        val maps = SfStageCatalog.randomMapSequence(
            total, SfStageCatalog.lightingForArcadeDifficulty(difficulty), rng,
        )
        return rivals.mapIndexed { i, rival ->
            val n = i + 1
            Step(
                index = n,
                rival = rival,
                // Mapa al azar + iluminación por dificultad (Fácil/Medio/Difícil)
                mapFile = maps[i],
                isBoss = n >= total - 2, // los 3 últimos: Tzitzímime, Yoalli, Presidenta
                isFinal = n == total,    // Yoalli Ehécatl
                extraMaps = if (n == 1) mapasDeRivalesOcultos(difficulty, plataforma) else emptyList(),
            )
        }
    }
}
