package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import ovh.gabrielhuav.pow.features.streetfighter.data.SfComboAction

// ────────────────────────────────────────────────────────────────────────────
// Etiquetas de los PASOS de un combo (hoja de combos, tutorial guiado y el aviso
// "lo que hiciste → lo que tocaba"), en el idioma del juego.
//
// Por qué existe: hasta 2026-11-22 las etiquetas estaban fijas en español dentro de
// `actionLabel()`, así que con la app en inglés el tutorial mezclaba "Jump-in" (dato en
// inglés) con "SALTA Y PATADA (A)". Medido en el simulador de iPhone; Android igual.
//
// ⚠️ Las etiquetas también deciden QUÉ BOTÓN se ilumina y de qué color va el chip: lo
// leen `botonDeEtiqueta()` (aquí) y `chipColor` (SfTutorialOverlay) buscando palabras de
// la etiqueta. Si cambias una etiqueta, el test `SfEtiquetasDeAccionTest` comprueba que el
// español y el inglés sigan señalando el mismo botón.
// ────────────────────────────────────────────────────────────────────────────

/** Etiqueta corta del paso [action]: inglés si [langTag] empieza por "en"; si no, español. */
internal fun etiquetaDeAccion(action: SfComboAction, langTag: String): String =
    if (langTag.lowercase().startsWith("en")) etiquetaEn(action) else etiquetaEs(action)

/**
 * Botón físico que nombra una etiqueta (X, Y, B, A, L1, L2, L3, R1, R2, R3), o null si el paso va
 * con el joystick. Lo usa el modo pelea para iluminar el botón que toca pulsar.
 */
internal fun botonDeEtiqueta(label: String): String? = when {
    label.contains("FATALITY") || label.contains("SÚPER") || label.contains("SUPER") -> "R2"
    label.contains("PARRY") -> "L1"
    // R3 antes que R1: "POWER THROW" contiene "THROW".
    label.contains("DERRIBO") || label.contains("POWER THROW") -> "R3"
    label.contains("AGARRE") || label.contains("THROW") -> "R1"
    label.contains("BURLA") || label.contains("TAUNT") -> "L2"
    label.contains("CONTRAATAQUE") || label.contains("COUNTER") -> "L3"
    label.contains("PUÑO LIGERO") || label.contains("LIGHT PUNCH") -> "X"
    label.contains("PUÑO MEDIO") || label.contains("MEDIUM PUNCH") -> "Y"
    label.contains("PUÑO FUERTE") || label.contains("HEAVY PUNCH") -> "B"
    // ↓ + puño / puño en el aire / especial (remate con puño)
    label.contains("PUÑO") || label.contains("PUNCH") -> "X"
    label.contains("PATADA") || label.contains("KICK") -> "A"
    else -> null
}

/**
 * 🆕 (2026-07-22) Gesto de JOYSTICK de un paso (para EXPLICAR el combo, no solo el botón), en
 * español o en inglés. null = el paso no lleva joystick. Se deduce de la etiqueta, que ya trae las
 * flechas.
 */
internal fun gestoDeEtiqueta(label: String): String? {
    // Gestos completos primero.
    when {
        label.contains("↓ ↘ →") -> return "↓ ↘ →"                                   // especial (hadouken)
        label.contains("DOBLE TOQUE →") || label.contains("DOUBLE TAP →") -> return "→ →" // dash
        label.contains("DOBLE TOQUE ←") || label.contains("DOUBLE TAP ←") -> return "← ←" // backdash
        // correr / fatality
        label.contains("SOSTÉN →") || label.contains("CORRE") ||
            label.contains("HOLD →") || label.contains("RUN") -> return "→ →"
        label.contains("SALTA") || label.contains("JUMP") -> return "↑"
    }
    val down = label.contains("↓")
    // Dirección horizontal: la EXPLÍCITA de la etiqueta manda. Si no hay flecha, la fuerza de la
    // PATADA la da el joystick (fuerte = ATRÁS ←, media = ADELANTE →), porque el botón es uno solo
    // → así la BARRIDA (↓ + patada fuerte) se muestra como ↓ ← y no como un simple ↓.
    val horiz = when {
        label.contains("→") -> "→"
        label.contains("←") || label.contains("ATRÁS") || label.contains("BACK") -> "←"
        label.contains("PATADA FUERTE") || label.contains("HEAVY KICK") -> "←"
        label.contains("PATADA MEDIA") || label.contains("MEDIUM KICK") -> "→"
        else -> null
    }
    return when {
        down && horiz != null -> "↓ $horiz"
        down -> "↓"
        label.contains("↑") -> "↑"
        else -> horiz
    }
}

// 🆕 (2026-07-22, pedido del dueño) Cada paso nombra el BOTÓN físico y/o el gesto exacto.
private fun etiquetaEs(action: SfComboAction): String = when (action) {
    SfComboAction.LIGHT_PUNCH -> "PUÑO LIGERO (X)"
    SfComboAction.MEDIUM_PUNCH -> "PUÑO MEDIO (Y)"
    SfComboAction.HEAVY_PUNCH -> "PUÑO FUERTE (B)"
    SfComboAction.LIGHT_KICK -> "PATADA LIGERA (A)"
    SfComboAction.MEDIUM_KICK -> "PATADA MEDIA (→ + A)"
    SfComboAction.HEAVY_KICK -> "PATADA FUERTE (← + A)"
    SfComboAction.CROUCH_PUNCH -> "↓ + PUÑO (X)"
    SfComboAction.CROUCH_KICK -> "↓ + PATADA (A)"
    SfComboAction.CROUCH_HEAVY_PUNCH -> "↓ + PUÑO FUERTE (B)"
    SfComboAction.SWEEP -> "BARRIDA: ↓ ← + PATADA (A)"
    SfComboAction.LONG_KICK -> "→ + PATADA FUERTE"
    SfComboAction.OVERHEAD -> "→ + PUÑO MEDIO (Y)"
    SfComboAction.AIR_PUNCH -> "SALTA Y PUÑO (X)"
    SfComboAction.AIR_KICK -> "SALTA Y PATADA (A)"
    SfComboAction.DASH_FORWARD -> "DOBLE TOQUE →"
    SfComboAction.DASH_BACKWARD -> "DOBLE TOQUE ←"
    SfComboAction.PARRY -> "PARRY (L1)"
    SfComboAction.GRAB -> "AGARRE (R1, PEGADO)"
    SfComboAction.TAUNT -> "BURLA (L2)"
    SfComboAction.COUNTER -> "CONTRAATAQUE (L3)"
    SfComboAction.POWER_THROW -> "DERRIBO CON PODER (R3, MEDIDOR)"
    SfComboAction.SPECIAL -> "↓ ↘ → + PUÑO"
    SfComboAction.SUPER_ART -> "SÚPER (R2, MEDIDOR LLENO)"
    SfComboAction.JUMP -> "SALTAR (JOYSTICK ↑)"
    SfComboAction.CROUCH -> "AGACHARSE (JOYSTICK ↓)"
    SfComboAction.WALK_FORWARD -> "CAMINAR ADELANTE (JOYSTICK →)"
    SfComboAction.RUN -> "TRAS EL DASH, SOSTÉN → (CORRER)"
    SfComboAction.BLOCK_HIGH -> "MANTENER ATRÁS (CUBRIRSE)"
    SfComboAction.FATALITY -> "FATALITY: CORRE Y PULSA R2"
}

private fun etiquetaEn(action: SfComboAction): String = when (action) {
    SfComboAction.LIGHT_PUNCH -> "LIGHT PUNCH (X)"
    SfComboAction.MEDIUM_PUNCH -> "MEDIUM PUNCH (Y)"
    SfComboAction.HEAVY_PUNCH -> "HEAVY PUNCH (B)"
    SfComboAction.LIGHT_KICK -> "LIGHT KICK (A)"
    SfComboAction.MEDIUM_KICK -> "MEDIUM KICK (→ + A)"
    SfComboAction.HEAVY_KICK -> "HEAVY KICK (← + A)"
    SfComboAction.CROUCH_PUNCH -> "↓ + PUNCH (X)"
    SfComboAction.CROUCH_KICK -> "↓ + KICK (A)"
    SfComboAction.CROUCH_HEAVY_PUNCH -> "↓ + HEAVY PUNCH (B)"
    SfComboAction.SWEEP -> "SWEEP: ↓ ← + KICK (A)"
    SfComboAction.LONG_KICK -> "→ + HEAVY KICK"
    SfComboAction.OVERHEAD -> "→ + MEDIUM PUNCH (Y)"
    SfComboAction.AIR_PUNCH -> "JUMP AND PUNCH (X)"
    SfComboAction.AIR_KICK -> "JUMP AND KICK (A)"
    SfComboAction.DASH_FORWARD -> "DOUBLE TAP →"
    SfComboAction.DASH_BACKWARD -> "DOUBLE TAP ←"
    SfComboAction.PARRY -> "PARRY (L1)"
    SfComboAction.GRAB -> "THROW (R1, UP CLOSE)"
    SfComboAction.TAUNT -> "TAUNT (L2)"
    SfComboAction.COUNTER -> "COUNTER (L3)"
    SfComboAction.POWER_THROW -> "POWER THROW (R3, METER)"
    SfComboAction.SPECIAL -> "↓ ↘ → + PUNCH"
    SfComboAction.SUPER_ART -> "SUPER (R2, FULL METER)"
    SfComboAction.JUMP -> "JUMP (JOYSTICK ↑)"
    SfComboAction.CROUCH -> "CROUCH (JOYSTICK ↓)"
    SfComboAction.WALK_FORWARD -> "WALK FORWARD (JOYSTICK →)"
    SfComboAction.RUN -> "AFTER THE DASH, HOLD → (RUN)"
    SfComboAction.BLOCK_HIGH -> "HOLD BACK (BLOCK)"
    SfComboAction.FATALITY -> "FATALITY: RUN AND PRESS R2"
}
