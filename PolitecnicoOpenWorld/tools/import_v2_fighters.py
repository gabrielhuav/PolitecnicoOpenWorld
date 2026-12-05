"""Importador v2 de peleadores dibujados por bloques (Titán, Espía, Militar, Cuauhtli).

Cada personaje vive en newSFAssets/<Carpeta>_v2/ con:
  B01.png ... B19.png        hojas de 1536x1024 (4 filas, una animación por fila) con fondo croma
  plantilla_titan_v1.json    estructura común: nombres de animación, tiempos y cajas del Titán v1
  original.json              (solo Espía/Militar/Cuauhtli) JSON anterior del personaje: de ahí se
                             toman la duración de sus especiales/súper, el momento en que pegan,
                             sus cajas de golpe y los eventos de proyectil.

Uso:  python tools/import_v2_fighters.py [titan|alebrije|espia|ceo|militar|cuauhtli ...]
      (sin argumentos importa los cuatro)

Reglas de tamaño (lo que pidió el dueño):
  * La guardia mide siempre GUARD_GAME_H unidades del juego, sin importar cuánto midiera el
    personaje en cada imagen de ChatGPT.
  * Cada fila se escala con UN SOLO factor (nunca cuadro por cuadro): el personaje no crece al
    golpear ni al recibir golpes, y no se encoge al caer o morir (acostado es más bajo, no más chico).
  * Los peleadores usan preserveSpriteScale en SfModels: el juego no los reescala por pose.
"""
from pathlib import Path
import json
import re
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

PROJECT = Path(__file__).resolve().parents[1]
NEW_ASSETS = PROJECT.parent / "newSFAssets"
ASSETS = PROJECT / "app/src/main/assets/STREETFIGHTER"

DENSITY = 2            # el atlas va al doble de resolución que el juego
GUARD_GAME_H = 100     # alto de la guardia en unidades del juego
PAD = 4                # separación entre sprites del atlas (evita sangrado al filtrar)
ATLAS_W = 4096

# ───────────────────────── estructura común de bloques (cuerpo) ─────────────────────────
# prefijo -> (bloque, [filas], cuadros por fila, tipo, referencia de escala)
# tipo: ground = pies en la línea de suelo de la fila; air = ancla en el borde inferior del cuadro
# referencia: índice de un cuadro en guardia (se iguala a la guardia), "median" (la mediana de la
#             fila es una pose de pie) o None (usa la escala de otra fila, ver SCALE_FROM)
BODY = {
    "idle": (1, [0], [6], "ground", 0), "forwards": (1, [1], [8], "ground", 0),
    "backwards": (1, [2], [8], "ground", 0), "run": (1, [3], [8], "ground", None),
    "jump-start": (2, [0], [3], "ground", 0), "jump-up": (2, [1], [6], "air", None),
    "jump-roll": (2, [2], [6], "air", None), "jump-back": (2, [3], [6], "air", None),
    "jump-land": (3, [0], [3], "ground", -1), "crouch-entry": (3, [1], [3], "ground", None),
    "crouch": (3, [2], [4], "ground", None), "crouch-rise": (3, [3], [3], "ground", -1),
    "idle-turn": (4, [0], [5], "ground", -1), "crouch-turn": (4, [1], [5], "ground", None),
    "dash": (4, [2], [6], "ground", 0), "backdash": (4, [3], [6], "ground", 0),
    "light-punch": (5, [0], [5], "ground", 0), "med-punch": (5, [1], [6], "ground", 0),
    "heavy-punch": (5, [2], [7], "ground", 0), "overhead": (5, [3], [7], "ground", 0),
    "light-kick": (6, [0], [5], "ground", 0), "med-kick": (6, [1], [6], "ground", 0),
    "heavy-kick": (6, [2], [7], "ground", 0), "long-kick": (6, [3], [7], "ground", 0),
    "crouch-punch": (7, [0], [5], "ground", None), "crouch-kick": (7, [1], [6], "ground", None),
    "crouch-hp": (7, [2], [6], "ground", None), "sweep": (7, [3], [7], "ground", None),
    "air-punch": (8, [0], [5], "air", None), "air-kick": (8, [1], [5], "air", None),
    "block-high": (8, [2], [4], "ground", 0), "block-low": (8, [3], [4], "ground", None),
    "parry-high": (9, [0], [5], "ground", 0), "parry-low": (9, [1], [5], "ground", None),
    "counter": (9, [2], [6], "ground", 0), "taunt": (9, [3], [6], "ground", 0),
    "grab": (10, [0], [6], "ground", 0), "throw": (10, [1], [7], "ground", None),
    "throw-followthrough": (10, [2], [5], "ground", -1), "power-grab-charge": (10, [3], [6], "ground", 0),
    "power-grab": (11, [0], [7], "ground", 0), "power-throw": (11, [1], [8], "ground", None),
    "power-throw-release": (11, [2], [6], "ground", -1),
    "hit-face": (12, [0], [5], "ground", 0), "hit-stomach": (12, [1], [5], "ground", 0),
    "hurt-crouch": (12, [2], [5], "ground", None), "stun": (12, [3], [6], "ground", 0),
    "fall": (13, [0], [7], "air", 0), "thrown": (13, [1], [7], "air", 0),
    "floor-reaction": (13, [2], [3], "ground", None), "getup": (13, [3], [7], "ground", -1),
    "special-light": (14, [0], [8], "ground", 0), "special-medium": (14, [1], [8], "ground", 0),
    "special": (14, [2, 3], [5, 5], "ground", 0),
    "super": (15, [0, 1], [6, 6], "ground", 0), "floral": (15, [2, 3], [5, 5], "ground", 0),
    "victory": (16, [0], [8], "ground", 0), "idle-relaxed": (16, [1], [6], "ground", "median"),
    "talk": (16, [2], [6], "ground", 0),
}
ROWS = {11: 3, 16: 3}
SCALE_FROM = {"run": "forwards", "jump-up": "jump-start", "jump-roll": "jump-start",
              "jump-back": "jump-start", "crouch-entry": "jump-land", "crouch": "jump-land",
              "crouch-turn": "idle-turn", "crouch-punch": "light-punch", "crouch-kick": "light-punch",
              "crouch-hp": "light-punch", "sweep": "light-punch", "air-punch": "block-high",
              "air-kick": "block-high", "block-low": "block-high", "parry-low": "parry-high",
              "throw": "grab", "power-throw": "power-grab", "hurt-crouch": "hit-face",
              "floor-reaction": "fall"}
# Bloques con la misma escala en todas sus filas: las filas sin referencia toman la de su bloque.
BODY_BLOCKS = set(range(1, 17))
UPWARD = {"crouch-hp"}
# Filas en las que el personaje no camina: se alinean por las piernas (ver "poses quietas").
STILL_ROWS = ("idle", "crouch", "block-high", "block-low", "stun", "idle-relaxed", "talk")
# Animaciones propias que no existen en la plantilla del Titán v1.
EXTRA_BODY = {"transform"}

# Cuadro de impacto: (cuadro del Titán v1, cuadro nuevo), ambos contando desde 1.
ANCHORS = {
    "light-punch": (5, 3), "med-punch": (4, 4), "heavy-punch": (5, 4), "overhead": (6, 5),
    "light-kick": (4, 3), "med-kick": (5, 4), "heavy-kick": (4, 4), "long-kick": (6, 4),
    "crouch-punch": (3, 3), "crouch-kick": (3, 4), "crouch-hp": (4, 4), "sweep": (4, 4),
    "air-punch": (3, 3), "air-kick": (3, 3), "grab": (6, 3), "power-grab": (11, 6),
    "power-throw": (9, 6), "counter": (6, 4), "special-light": (7, 6),
    "special-medium": (9, 6), "special": (12, 7), "floral": (5, 5), "super": (16, 7),
}

# ───────────────────────── personajes ─────────────────────────
# fx: efecto -> (bloque, filas, cuadros, [(prefijo cuerpo, primer cuadro)], ancla, dx, dy, tamaño)
#     ancla: center / bottom / left (borde izquierdo en dx: rayos y fogonazos)
#     dx, dy en unidades del juego desde los pies; un par (a, b) avanza de a a b durante el efecto
# proj: fuerza -> ([(bloque, fila)] vuelo, [(bloque, fila)] impacto)
CHARS = {
    "titan": dict(
        folder="TitanBienestar_v2", title="TitanBienestar", data="titan_bienestar",
        key="cyan", fx_display=1.5, extend={"special": 12}, half_atlas=True,
        finalized_sheet="B09_recortes_finales.png",
        # Transformación en Alebrije Espiritual (BONUS_POWER_2): T1 del Alebrije + humo y pétalos.
        files={20: "T1.png", 21: "A18.png"}, rows={20: 4, 21: 4}, keys={20: "blue", 21: "blue"},
        body={"transform": (20, [0, 1, 2, 3], [6, 6, 6, 6], "ground", 0)},
        transform_ticks=4,
        anchors={}, proj_size=0.8,
        proj={"": ([(17, 0)], [(17, 1)])},
        fx={
            "floral-arc": (17, [2], [6], [("floral", 3)], "center", 42, -58, 1.0),
            "floral-burst": (17, [3], [6], [("floral", 5)], "bottom", 70, 2, 0.9),
            "candle-crown": (18, [0], [5], [("special-medium", 2)], "bottom", 0, -108, 0.6),
            "candle-petals": (18, [1], [6], [("special-medium", 3)], "center", 0, -52, 0.85),
            "stomp-effect": (18, [2], [6], [("special", 7)], "center", 6, -2, 1.0),
            "stomp-smoke": (18, [3], [6], [("special", 7)], "bottom", 6, 2, 0.8),
            "alebrije-procession": (19, [0, 1], [4, 4], [("super", 3)], "bottom", (10, 110), 2, 1.0),
            "super-impact": (19, [2], [6], [("super", 7)], "bottom", 100, 2, 1.0),
            "super-petals": (19, [3], [6], [("super", 7)], "center", 80, -50, 1.0),
            "transform-aura": (21, [0], [6], [("transform", 9)], "bottom", 0, 4, 1.0),
            "transform-petals": (21, [1], [6], [("transform", 15)], "center", 0, -70, 1.0),
        }),
    "alebrije": dict(
        folder="AlebrijeEspiritual_v2", title="AlebrijeEspiritual", data="alebrije_espiritual",
        key="blue", fx_display=1.5, extend={},
        files={**{n: f"A{n:02d}.png" for n in range(1, 19)}, 20: "T1.png"},
        rows={15: 2, 20: 4},
        # El remate usa los dibujos del súper (el Alebrije no tiene bloque de remate propio).
        body={"floral": (15, [0, 1], [6, 6], "ground", 0)},
        # Alto de la guardia: el del Alebrije en T1 respecto a la catrina del mismo cuadro, que mide
        # lo mismo que la guardia del Titán. Así el cráneo conserva su tamaño al transformarse.
        guard_h=lambda sh: GUARD_GAME_H * (
            sh.frames(20, [3])[-1][0].height / sh.frames(20, [0])[0][0].height),
        anchors={"special-light": 5, "special-medium": 5, "special": 7, "super": 7, "floral": 7},
        proj_size=0.8,
        proj={"": ([(17, 0)], [(17, 1)])},
        melee={"special-medium": [10, -80, 70, 40], "special": [0, -30, 80, 32]},
        drop_events=["medium", "heavy"],
        # A14 fila 3, cuadro 5: el Alebrije sale cortado por arriba en la hoja original.
        alias={"special-5": "special-4"},
        fx={
            "claw-arc": (17, [2], [6], [("special-medium", 3)], "center", 45, -60, 0.9),
            "dive-impact": (17, [3], [6], [("special", 7)], "bottom", 20, 2, 1.0),
            "alebrije-procession": (18, [2, 3], [4, 4], [("super", 3)], "bottom", (10, 140), 2, 0.8),
            "super-petals": (18, [1], [6], [("super", 8)], "center", 70, -60, 0.8),
        }),
    "espia": dict(
        folder="EspiaAsiatica_v2", title="EspiaAsiatica", data="espia_asiatica",
        key="cyan", fx_display=1.0, extend={}, body_fit=True,
        # Calibración de la guardia previa a la sustitución de los bloques B02–B09.
        guard_reference_px=230.52, finalized_sheet="B02_B09_recortes_finales.webp",
        scale_fix={"grab": 1.07, "throw-followthrough": 1.07, "power-grab-charge": 1.07},
        # Transformación en CEO (BONUS_POWER_2): T1 de CEO + anillos y píxeles de render (C18).
        files={20: "T1.png", 21: "C18.png"}, rows={20: 4, 21: 4}, keys={20: "magenta", 21: "magenta"},
        body={"transform": (20, [0, 1, 2, 3], [6, 6, 6, 6], "ground", 0)},
        transform_ticks=4,
        anchors={"special-light": 6, "special-medium": 6, "special": 7, "super": 7, "floral": 8},
        proj_size=0.55,
        proj={"light": ([(17, 0)], [(17, 1)]), "medium": ([(17, 2)], [(17, 3)])},
        fx={
            "card-charge": (18, [2], [6], [("special-light", 2), ("special-medium", 2)], "center", 40, -60, 0.45),
            "card-sparks": (18, [3], [6], [("special-light", 6)], "left", 46, -62, 0.5),
            "slam-ring": (18, [0], [6], [("special", 7)], "bottom", 42, 2, 0.9),
            "slam-cracks": (18, [1], [6], [("special", 7)], "bottom", 42, 2, 0.9),
            "super-beam": (19, [0, 1], [4, 4], [("super", 6)], "left", 46, -62, 1.0),
            "super-impact": (19, [2], [6], [("super", 7)], "center", 160, -60, 0.8),
            "super-pixels": (19, [3], [6], [("super", 7)], "center", 150, -60, 0.8),
            "render-pixels": (21, [1], [6], [("transform", 7)], "center", 0, -55, 1.0),
            "render-rings": (21, [0], [6], [("transform", 13)], "center", 0, -55, 1.0),
        }),
    # CEO: transformación de la Espía. Mismos tiempos que ella (original.json = el de la Espía):
    # especial ligero y medio lanzan un chip, el fuerte (Overclock) es cuerpo a cuerpo.
    "ceo": dict(
        folder="CEO_v2", title="CEO", data="ceo",
        key="magenta", fx_display=1.0, extend={}, body_fit=True,
        # Medido a ojo comparando cabezas: de pie erguido (C16) el ajuste por cuerpo lo agranda.
        scale_fix={"victory": 0.88, "idle-relaxed": 0.87, "talk": 0.92, "super": 1.06, "floral": 1.08,
                   "special-medium": 1.1},
        # El bloque 14 rehecho trae 7 cuadros en las filas del chip y de la palma.
        body={"special-light": (14, [0], [7], "ground", 0), "special-medium": (14, [1], [7], "ground", 0)},
        files={**{n: f"C{n:02d}.png" for n in range(1, 19)}, 20: "T1.png"},
        rows={20: 4},
        # Alto de la guardia: el de CEO en T1 respecto a la Espía del mismo dibujo (que mide lo
        # mismo que la guardia de la Espía en el juego). Así la cabeza no cambia al transformarse.
        guard_h=lambda sh: GUARD_GAME_H * (
            sh.frames(20, [3])[-1][0].height / sh.frames(20, [0])[0][0].height),
        anchors={"special-light": 5, "special-medium": 5, "special": 5, "super": 7, "floral": 6},
        proj_size=0.5,
        proj={"light": ([(17, 0)], [(17, 1)]), "medium": ([(17, 0)], [(17, 1)])},
        fx={
            "palm-burst": (17, [2], [6], [("special-medium", 5)], "left", 46, -62, 0.6),
            "overclock-wave": (17, [3], [6], [("special", 5)], "bottom", 30, 2, 0.9),
            "chip-rain": (18, [2], [6], [("super", 6)], "center", 150, -95, 0.9),
            "rain-impact": (18, [3], [6], [("super", 7)], "bottom", 150, 2, 0.9),
            "despido-burst": (17, [2], [6], [("floral", 6)], "left", 46, -60, 0.7),
        }),
    "militar": dict(
        folder="MilitarFuturista_v2", title="MilitarFuturista", data="militar_futurista",
        key="magenta", fx_display=1.0, extend={}, match_light=True,
        scale_fix={"special-light": 0.92, "special-medium": 0.92, "special": 0.92},
        # Transformación en Infección Biomédica (BONUS_POWER_2): T1 de Infección + esporas y tendones.
        files={20: "T1_infeccion.png", 21: "B18_infeccion.png"}, rows={20: 4, 21: 4},
        keys={20: "magenta", 21: "magenta"},
        body={"transform": (20, [0, 1, 2, 3], [6, 6, 5, 5], "ground", 0)},
        transform_ticks=4,
        anchors={"special-light": 5, "special-medium": 6, "special": 6, "super": 7, "floral": 6},
        proj_size=0.55,
        proj={"light": ([(17, 0)], [(17, 1)]), "medium": ([(17, 2)], [(17, 3)]),
              "heavy": ([(18, 0)], [(18, 1)])},
        fx={
            "muzzle": (18, [2], [6], [("special-light", 5)], "left", 50, -58, 0.5),
            "shield-sparks": (18, [3], [6], [("special-medium", 6), ("special", 6)], "left", 48, -55, 0.6),
            "rocket": (19, [0], [6], [("super", 5)], "center", (40, 190), -95, 0.6),
            "rocket-blast": (19, [1], [6], [("super", 8)], "bottom", 200, 2, 1.0),
            "cannon-shot": (19, [3], [6], [("floral", 4)], "left", 50, -55, 0.8),
            "infection-spores": (21, [0], [6], [("transform", 7)], "bottom", 0, 2, 1.0),
            "infection-tendrils": (21, [1], [6], [("transform", 15)], "bottom", 0, 2, 0.9),
        }),
    # Infección Biomédica: transformación del Militar. Criatura de cuatro patas, máximo 6 cuadros
    # por fila. Tiempos del JSON anterior de Infección; el especial ligero escupe, el medio y el
    # fuerte son cuerpo a cuerpo. Las hojas B02-B16 ya vienen con el color igualado al B01.
    "infeccion": dict(
        folder="InfeccionBiomedica_v2", title="InfeccionBiomedica", data="infeccion_biomedica",
        key="magenta", fx_display=1.0, extend={},
        rows={20: 4},
        files={20: "T1.png"},
        body={
            "forwards": (1, [1], [6], "ground", 0), "backwards": (1, [2], [6], "ground", 0),
            "run": (1, [3], [6], "ground", None),
            "heavy-punch": (5, [2], [6], "ground", 0), "overhead": (5, [3], [6], "ground", 0),
            "heavy-kick": (6, [2], [6], "ground", 0), "long-kick": (6, [3], [6], "ground", 0),
            "crouch-punch": (7, [0], [6], "ground", None), "sweep": (7, [3], [6], "ground", None),
            "throw": (10, [1], [6], "ground", None),
            "power-grab": (11, [0], [6], "ground", 0), "power-throw": (11, [1], [6], "ground", None),
            "fall": (13, [0], [6], "air", 0), "thrown": (13, [1], [6], "air", 0),
            "getup": (13, [3], [6], "ground", -1),
            "special-light": (14, [0], [6], "ground", 0), "special-medium": (14, [1], [6], "ground", 0),
            "victory": (16, [0], [6], "ground", 0),
        },
        # Alto de la guardia: el de la criatura en T1 respecto al Militar del mismo dibujo (que mide
        # lo mismo que la guardia del Militar en el juego).
        guard_h=lambda sh: GUARD_GAME_H * (
            sh.frames(20, [3])[-1][0].height / sh.frames(20, [0])[0][0].height),
        anchors={"special-light": 4, "special-medium": 4, "special": 6, "super": 7, "floral": 7,
                 "power-grab": 4, "power-throw": 5, "crouch-punch": 3},
        proj_size=0.5,
        proj={"light": ([(17, 0)], [(17, 1)])},
        melee={"special-medium": [10, -50, 80, 40], "special": [0, -40, 85, 40]},
        drop_events=["medium", "heavy"],
        event_offset={"light": (58, -55)},  # el escupitajo sale de la boca
        fx={
            "claw-slash": (17, [2], [6], [("special-medium", 3)], "center", 55, -45, 0.8),
            "charge-impact": (17, [3], [6], [("special", 6)], "bottom", 60, 2, 0.8),
            "ground-spikes": (18, [2], [6], [("super", 6)], "bottom", 110, 2, 1.0),
            "super-blast": (18, [3], [6], [("super", 8)], "bottom", 110, 2, 0.9),
            "devour-slash": (17, [2], [6], [("floral", 6)], "center", 50, -40, 0.7),
        }),
    "cuauhtli": dict(
        folder="Cuauhtli_v2", title="Cuauhtli", data="cuauhtli",
        key="magenta", fx_display=1.0, extend={},
        finalized_sheet="B09_B18_recortes_finales.webp",
        # Transformación en Guerrero Mictlán (BONUS_POWER_2): T1 del Guerrero + llamas y ceniza (G18).
        files={20: "T1_mictlan.png", 21: "G18_mictlan.png"}, rows={20: 4, 21: 4},
        keys={20: "magenta", 21: "magenta"},
        body={"transform": (20, [0, 1, 2, 3], [6, 6, 6, 6], "ground", 0)},
        transform_ticks=4,
        anchors={"special-light": 5, "special-medium": 5, "special": 6, "super": 9, "floral": 7},
        proj_size=0.55,
        proj={"heavy": ([(17, 1)], [(17, 2), (17, 3)])},
        fx={
            "wind-charge": (17, [0], [6], [("special", 2)], "center", 35, -55, 0.55),
            "spear-flash": (18, [0], [6], [("special-light", 4)], "left", 70, -60, 0.6),
            "shield-flash": (18, [1], [6], [("special-medium", 4)], "center", 50, -55, 0.55),
            "blue-eagle": (19, [0, 1], [4, 4], [("super", 3)], "center", (60, 40), -110, 0.9),
            "super-ring": (18, [2], [6], [("super", 9)], "bottom", 20, 2, 1.0),
            "super-blast": (19, [2], [6], [("super", 9)], "bottom", 30, 2, 0.9),
            "golden-eagle": (19, [3], [6], [("floral", 3)], "center", (40, 170), -70, 0.9),
            "feathers": (18, [3], [6], [("floral", 5)], "center", 120, -60, 0.6),
            "mictlan-ash": (21, [1], [6], [("transform", 7)], "bottom", 0, 2, 0.9),
            "mictlan-flames": (21, [0], [6], [("transform", 15)], "bottom", 0, 2, 1.0),
        }),
    # Guerrero Mictlán: transformación de Cuauhtli. Tiempos del Cuauhtli anterior; el especial
    # ligero lanza el cráneo de fuego, el medio es zarpazo y el fuerte (Descenso) golpea el suelo.
    # Las hojas G02-G16 ya vienen con el color igualado al G01.
    "mictlan": dict(
        folder="GuerreroMictlan_v2", title="GuerreroMictlan", data="guerrero_mictlan",
        key="magenta", fx_display=1.0, extend={},
        # G03: el último cuadro del aterrizaje ya está agachado; se tomaba como pose de pie.
        scale_fix={"jump-land": 180 / 241},
        rows={20: 4},
        files={**{n: f"G{n:02d}.png" for n in range(1, 19)}, 20: "T1.png"},
        body={
            "forwards": (1, [1], [6], "ground", 0), "backwards": (1, [2], [6], "ground", 0),
            "run": (1, [3], [6], "ground", None),
            "light-punch": (5, [0], [4], "ground", 0),
            "heavy-punch": (5, [2], [6], "ground", 0), "overhead": (5, [3], [6], "ground", 0),
            "heavy-kick": (6, [2], [6], "ground", 0), "long-kick": (6, [3], [6], "ground", 0),
            "sweep": (7, [3], [6], "ground", None),
            "block-high": (8, [2], [5], "ground", 0), "block-low": (8, [3], [5], "ground", None),
            "throw": (10, [1], [6], "ground", None),
            "power-grab": (11, [0], [6], "ground", 0), "power-throw": (11, [1], [6], "ground", None),
            "fall": (13, [0], [6], "air", 0), "thrown": (13, [1], [6], "air", 0),
            "getup": (13, [3], [6], "ground", -1),
            "special-light": (14, [0], [6], "ground", 0), "special-medium": (14, [1], [6], "ground", 0),
            "victory": (16, [0], [6], "ground", 0),
        },
        guard_h=lambda sh: GUARD_GAME_H * (
            sh.frames(20, [3])[-1][0].height / sh.frames(20, [0])[0][0].height),
        anchors={"special-light": 4, "special-medium": 4, "special": 6, "super": 7, "floral": 7,
                 "power-grab": 4, "power-throw": 5},
        proj_size=0.5,
        proj={"light": ([(17, 0)], [(17, 1)])},
        melee={"special": [0, -20, 80, 30]},
        fx={
            "claw-fire": (17, [2], [6], [("special-medium", 3)], "center", 50, -60, 0.7),
            "descent-ring": (17, [3], [6], [("special", 6)], "bottom", 30, 2, 0.9),
            "skeleton-hands": (18, [2], [6], [("super", 5)], "bottom", 120, 2, 0.9),
            "super-blast": (18, [3], [6], [("super", 8)], "bottom", 120, 2, 0.9),
            "offering-burst": (17, [1], [6], [("floral", 7)], "bottom", 50, 2, 0.6),
        }),
}

# Especiales con tiempos y cajas del personaje original (solo Espía/Militar/Cuauhtli).
SPECIALS = [("special1Light", "special-light", "light"), ("special1Medium", "special-medium", "medium"),
            ("special1Heavy", "special", "heavy")]


# ───────────────────────── recorte ─────────────────────────
def key_masks(rgb, key):
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    if key == "blue":
        # Azul puro: un solo canal alto. "Contaminado" = azul muy por encima de rojo y verde.
        background = (b > 170) & (r < 90) & (g < 90)
        excess = b - np.maximum(r, g)
        return background, excess > 60, excess > 110
    if key == "cyan":
        hi1, hi2, lo = g, b, r
    else:  # magenta
        hi1, hi2, lo = r, b, g
    background = (np.minimum(hi1, hi2) - lo > 70) & (hi1 > 140) & (hi2 > 140)
    # "Contaminado" por el croma: los dos canales altos parecidos entre sí y bastante sobre el bajo.
    balanced = (np.minimum(hi1, hi2) > 0.65 * np.maximum(hi1, hi2))
    tinted = balanced & (np.minimum(hi1, hi2) - lo > 15)
    strong = balanced & (np.minimum(hi1, hi2) - lo > 35)
    return background, tinted, strong


def load_mask(src, block, key, files=None):
    name = (files or {}).get(block, f"B{block:02d}.png")
    rgb = np.array(Image.open(src / name).convert("RGB")).astype(int)
    background, _, _ = key_masks(rgb, key)
    fg = ~background
    labels, count = ndimage.label(fg)
    if count:
        sizes = ndimage.sum(fg, labels, range(1, count + 1))
        keep = np.zeros(count + 1, bool)
        for i, (sl, size) in enumerate(zip(ndimage.find_objects(labels), sizes)):
            # Fuera motas y líneas de sombra bajo los pies (muy planas).
            keep[i + 1] = size >= 25 and (sl[0].stop - sl[0].start) > 4
        fg = keep[labels]
    return rgb, fg


# ───────────────────────── color uniforme ─────────────────────────
# ChatGPT cambia un poco el tono de una hoja a otra (cabello más claro, abrigo más café...).
# Cada hoja de cuerpo (bloques 2-16) se lleva a la paleta del Bloque 1: se agrupan sus colores
# en 14 tonos (k-means en Lab), cada tono se empareja con el más parecido de la paleta del
# Bloque 1 y se desplaza hacia él. Así el cabello se empareja con el cabello y la piel con la
# piel aunque tengan el mismo matiz, y no se inventan colores nuevos.
_COLOR_REF = {}
PALETTE_K = 18


def _palette(lab, ink):
    from scipy.cluster.vq import kmeans2
    pts = lab[ink][::7]
    centers, _ = kmeans2(pts, PALETTE_K, minit="++", seed=0)
    return centers


def _hue_sectors(lab, ink):
    """Sector de matiz (12 de 30°) de cada píxel con color; -1 en grises y negros."""
    chroma = np.hypot(lab[..., 1], lab[..., 2])
    ang = (np.degrees(np.arctan2(lab[..., 2], lab[..., 1])) + 360) % 360
    sec = (ang // 30).astype(int)
    sec[~ink | (chroma < 6)] = -1
    return sec


def _sector_means(lab, sec):
    return {int(k): lab[sec == k][:, 1:].mean(0) for k in np.unique(sec[sec >= 0])
            if (sec == k).sum() >= 300}


def set_color_ref(rgb, fg, ref_key):
    from skimage import color as _c
    ink = ndimage.binary_erosion(fg, iterations=2)
    lab = _c.rgb2lab(rgb.astype(np.uint8))
    _COLOR_REF[ref_key] = _palette(lab, ink)
    _COLOR_REF[ref_key + ":hue"] = _sector_means(lab, _hue_sectors(lab, ink))
    sec = _hue_sectors(lab, ink)
    _COLOR_REF[ref_key + ":light"] = {int(k): float(lab[sec == k][:, 0].mean())
                                      for k in np.unique(sec[sec >= 0]) if (sec == k).sum() >= 300}


def match_light(rgb, fg, ref_key, limit=12):
    """Brillo de cada matiz igual al de la guardia (desplaza L sin aplanar el sombreado)."""
    from skimage import color as _c
    ref = _COLOR_REF.get(ref_key + ":light")
    if not ref:
        return rgb
    ink = ndimage.binary_erosion(fg, iterations=1)
    lab = _c.rgb2lab(rgb.astype(np.uint8))
    sec = _hue_sectors(lab, ink)
    for k in np.unique(sec[sec >= 0]):
        k = int(k)
        if k in ref and (sec == k).sum() >= 300:
            delta = float(np.clip(ref[k] - lab[sec == k][:, 0].mean(), -limit, limit))
            lab[sec == k, 0] += delta
    new = (np.clip(_c.lab2rgb(lab), 0, 1) * 255).round().astype(int)
    new[~ink] = rgb[~ink]
    return new


def match_hues(rgb, fg, ref_key):
    """Ajuste fino: el promedio de cada matiz (a, b) igual al de la guardia; el brillo no cambia."""
    from skimage import color as _c
    ref = _COLOR_REF.get(ref_key + ":hue")
    if not ref:
        return rgb
    ink = ndimage.binary_erosion(fg, iterations=1)
    lab = _c.rgb2lab(rgb.astype(np.uint8))
    sec = _hue_sectors(lab, ink)
    for k, mean in _sector_means(lab, sec).items():
        if k in ref:
            delta = np.clip(ref[k] - mean, -8, 8)
            lab[sec == k, 1:] += delta
    new = (np.clip(_c.lab2rgb(lab), 0, 1) * 255).round().astype(int)
    new[~ink] = rgb[~ink]
    return new


def match_colors(rgb, fg, ref_key):
    from skimage import color as _c
    ref = _COLOR_REF.get(ref_key)
    if ref is None:
        return rgb
    ink = ndimage.binary_erosion(fg, iterations=1)
    lab = _c.rgb2lab(rgb.astype(np.uint8))
    tc = _palette(lab, ink)
    dist = np.sqrt(((tc[:, None, 1:] - ref[None, :, 1:]) ** 2).sum(-1) +
                   (0.6 * (tc[:, None, 0] - ref[None, :, 0])) ** 2)
    shift = ref[dist.argmin(1)] - tc
    px = lab[ink]
    d = np.sqrt(((px[:, None, :] - tc[None]) ** 2).sum(-1))
    w = np.exp(-(d / 6) ** 2)
    w /= w.sum(1, keepdims=True) + 1e-9
    out = lab.copy()
    out[ink] = px + w @ shift
    new = (np.clip(_c.lab2rgb(out), 0, 1) * 255).round().astype(int)
    new[~ink] = rgb[~ink]
    return new


def runs(occupied, wanted, density=None):
    idx = np.flatnonzero(occupied)
    out, start, prev = [], idx[0], idx[0]
    for i in idx[1:]:
        if i - prev > 2:
            out.append([start, prev + 1])
            start = i
        prev = i
    out.append([start, prev + 1])
    while len(out) > wanted:  # junta los huecos más chicos hasta tener los cuadros pedidos
        gaps = [out[i + 1][0] - out[i][1] for i in range(len(out) - 1)]
        k = int(np.argmin(gaps))
        out[k:k + 2] = [[out[k][0], out[k + 1][1]]]
    while len(out) < wanted and density is not None:
        # Dos cuadros que se tocan: parte el tramo más ancho por la columna con menos tinta.
        k = max(range(len(out)), key=lambda i: out[i][1] - out[i][0])
        x0, x1 = out[k]
        lo, hi = x0 + (x1 - x0) // 4, x1 - (x1 - x0) // 4
        cut = lo + int(np.argmin(density[lo:hi]))
        out[k:k + 1] = [[x0, cut], [cut, x1]]
    if len(out) != wanted:
        raise ValueError(f"se esperaban {wanted} tramos y hay {len(out)}")
    return out


class Sheets:
    def __init__(self, cfg, src):
        self.cfg, self.src, self.cache = cfg, src, {}
        self.body = {**BODY, **cfg.get("body", {})}
        self.counts = {}
        for spec in list(self.body.values()) + list(cfg["fx"].values()):
            for row, n in zip(spec[1], spec[2]):
                self.counts.setdefault(spec[0], {})[row] = n
        for fly, hit in cfg["proj"].values():
            for block, row in fly + hit:
                self.counts.setdefault(block, {})[row] = 6

    def block(self, block):
        if block in self.cache:
            return self.cache[block]
        key = self.cfg.get("keys", {}).get(block, self.cfg["key"])
        rgb, fg = load_mask(self.src, block, key, self.cfg.get("files"))
        counts = self.counts[block]
        rows_here = {**ROWS, **self.cfg.get("rows", {})}.get(block, 4)
        bands = runs(fg.any(1), rows_here, fg.sum(1))  # filas que se tocan: corte por la línea con menos tinta
        if self.cfg.get("match_colors", True) and block in BODY_BLOCKS:
            # Cada FILA (cada animación) se iguala a la guardia: ChatGPT a veces cambia el tono
            # dentro de la misma hoja (p. ej. el puño medio del Militar más verde que el ligero).
            ref_key = str(self.src)
            if block == 1:
                y0, y1 = bands[0]
                set_color_ref(rgb[y0:y1], fg[y0:y1], ref_key)
            elif ref_key not in _COLOR_REF:
                self.block(1)
            rgb = rgb.copy()
            for row, (y0, y1) in enumerate(bands):
                if block == 1 and row == 0:
                    continue
                if fg[y0:y1].sum() > 2000:
                    for _ in range(2):  # la segunda pasada corrige lo que quedó de diferencia
                        rgb[y0:y1] = match_colors(rgb[y0:y1], fg[y0:y1], ref_key)
                    rgb[y0:y1] = match_hues(rgb[y0:y1], fg[y0:y1], ref_key)
                    if self.cfg.get("match_light"):
                        rgb[y0:y1] = match_light(rgb[y0:y1], fg[y0:y1], ref_key)
        result = {}
        for row, (y0, y1) in enumerate(bands):
            if row not in counts:
                continue
            cells = []
            for x0, x1 in runs(fg[y0:y1].any(0), counts[row], fg[y0:y1].sum(0)):
                m = fg[y0:y1, x0:x1].copy()
                if block in BODY_BLOCKS:
                    # Solo el cuerpo: fuera pedazos sueltos que vienen del cuadro vecino.
                    lab, n = ndimage.label(ndimage.binary_dilation(m, iterations=2))
                    if n > 1:
                        sizes = ndimage.sum(m, lab, range(1, n + 1))
                        big = int(np.argmax(sizes)) + 1
                        m &= lab == big
                ys, xs = np.nonzero(m)
                box = (x0 + xs.min(), y0 + ys.min(), x0 + xs.max() + 1, y0 + ys.max() + 1)
                cell_mask = np.zeros_like(fg)
                cell_mask[y0:y1, x0:x1] = m
                cells.append([sprite(rgb, cell_mask, box, key), box[3]])
            ground = int(np.median([c[1] for c in cells]))
            result[row] = [(im, max(0, ground - bottom)) for im, bottom in cells]
        self.cache[block] = result
        return result

    def frames(self, block, rows):
        if block == 20 and 20 not in self.cache and not self.counts.get(20):
            self.counts[20] = {0: 6, 1: 6, 2: 6, 3: 6}
        cut = self.block(block)
        return [cell for row in rows for cell in cut[row]]


def sprite(rgb, fg, box, key):
    x0, y0, x1, y1 = box
    sub = rgb[y0:y1, x0:x1].copy()
    alpha = fg[y0:y1, x0:x1].astype(np.uint8) * 255
    _, tinted, strong = key_masks(sub, key)
    edge1 = (alpha > 0) & ndimage.binary_dilation(alpha == 0, iterations=1)
    alpha[edge1 & strong] = 0                       # halo del croma en el borde: fuera
    near = (alpha > 0) & ndimage.binary_dilation(alpha == 0, iterations=2)
    fix = near & tinted                             # y el que queda se "descontamina"
    if key == "blue":
        cap = np.maximum(sub[..., 0], sub[..., 1]) + 40
        sub[..., 2] = np.where(fix, np.minimum(sub[..., 2], cap), sub[..., 2])
    else:
        if key == "cyan":
            lo, hi = 0, (1, 2)
        else:
            lo, hi = 1, (0, 2)
        base = sub[..., lo]
        for c in hi:
            ch = sub[..., c]
            other = sub[..., hi[1] if c == hi[0] else hi[0]]
            cap = np.maximum(base + 30, np.minimum(ch, other) - 50)
            sub[..., c] = np.where(fix, np.minimum(ch, cap), ch)
    img = np.dstack([np.clip(sub, 0, 255).astype(np.uint8), alpha])
    return Image.fromarray(img, "RGBA")


def fit_body_scale(ref, im, lo=0.7, hi=1.45, body=0.62):
    """Escala con la que el cuerpo de `im` (su parte baja) encima mejor sobre el de `ref`.

    Devuelve (IoU, escala). Pies alineados abajo; se prueban desplazamientos horizontales."""
    R = np.asarray(ref.getchannel("A")) > 100
    H, W = R.shape
    cut = int(H * (1 - body))
    ref_body = R[cut:]
    ref_pixels = np.count_nonzero(ref_body)
    best = (0.0, 1.0)
    for k in np.arange(lo, hi, 0.01):
        w, h = max(1, round(im.width * k)), max(1, round(im.height * k))
        M = np.asarray(im.resize((w, h), Image.Resampling.NEAREST).getchannel("A")) > 100
        target_body = M[max(0, h - len(ref_body)):]
        target_pixels = np.count_nonzero(target_body)
        rows = len(target_body)
        score = 0.0
        for dx in range(0, W + w, 3):
            left, right = max(w, dx), min(w + W, dx + w)
            if left >= right:
                continue
            overlap = ref_body[-rows:, left - w:right - w] & target_body[:, left - dx:right - dx]
            inter = np.count_nonzero(overlap)
            if inter:
                score = max(score, inter / (ref_pixels + target_pixels - inter))
        if score > best[0]:
            best = (score, float(k))
    return best


def resize(im, factor):
    w, h = max(1, round(im.width * factor)), max(1, round(im.height * factor))
    out = im.resize((w, h), Image.Resampling.LANCZOS)
    a = np.array(out)
    a[..., 3] = np.where(a[..., 3] < 40, 0, np.where(a[..., 3] > 200, 255, a[..., 3]))
    return Image.fromarray(a, "RGBA")


# Súper (R2) de los peleadores con impacto por caja: duración total, momento del impacto (ticks),
# alcance horizontal de la caja (unidades del juego) y cuántos ticks dura activa.
SUPER_FIX = {
    "espia": dict(total=60, hit_t=22, reach=200, span=24),
    "ceo": dict(total=60, hit_t=22, reach=200, span=24),
    "militar": dict(total=60, hit_t=22, reach=230, span=24),
    "infeccion": dict(total=60, hit_t=22, reach=170, span=24),
    "cuauhtli": dict(total=60, hit_t=22, reach=170, span=24),
    "mictlan": dict(total=60, hit_t=22, reach=170, span=24),
}


def timed(keys, total, anchor, anchor_t):
    """Reparte `total` ticks entre los cuadros, con el cuadro `anchor` empezando en `anchor_t`."""
    anchor = max(0, min(anchor, len(keys) - 1))
    anchor_t = max(anchor, min(anchor_t, total - (len(keys) - anchor)))
    steps = []

    def spread(sub, ticks):
        if not sub:
            return
        base, rest = divmod(max(ticks, len(sub)), len(sub))
        steps.extend([[k, base + int(i < rest)] for i, k in enumerate(sub)])
    spread(keys[:anchor], anchor_t)
    spread(keys[anchor:], total - anchor_t)
    return steps + [[keys[-1], -1]]


def anim_info(data, name, strength=None):
    """Duración, momento del impacto y caja de golpe de una animación del JSON original."""
    seq = data["animations"][name]
    total = sum(d for _, d in seq if d > 0)
    t, hit_t, boxes = 0, None, []
    times = []
    for key, d in seq:
        times.append(t)
        box = data["frames"][key].get("hit")
        if box:
            boxes.append(box)
            hit_t = t if hit_t is None else hit_t
        t += max(d, 0)
    event = (data.get("events", {}).get("projectile", {}) or {}).get(strength) if strength else None
    event_t = times[min(event["frame"], len(times) - 1)] if event else None
    box = max(boxes, key=lambda b: b[2] * b[3]) if boxes else None
    span = 0
    if boxes:
        last = max(i for i, (k, _) in enumerate(seq) if data["frames"][k].get("hit"))
        span = times[last] - hit_t + max(seq[last][1], 1)
    return dict(total=total, hit_t=hit_t, event=event, event_t=event_t, box=box, span=span)


# ───────────────────────── construcción ─────────────────────────
def build(name, output=None):
    cfg = CHARS[name]
    src = NEW_ASSETS / cfg["folder"]
    sheets = Sheets(cfg, src)
    anchors = dict(ANCHORS)
    for prefix, new in cfg["anchors"].items():
        anchors[prefix] = (ANCHORS[prefix][0], new)

    template = json.loads((src / "plantilla_titan_v1.json").read_text(encoding="utf-8"))
    original = None
    if (src / "original.json").exists():
        original = json.loads((src / "original.json").read_text(encoding="utf-8"))
    old_frames, old_anims = template["frames"], template["animations"]
    groups = {}
    for key in old_frames:
        groups.setdefault(re.sub(r"-\d+$", "", key), []).append(key)
    for keys in groups.values():
        keys.sort(key=lambda k: int(k.rsplit("-", 1)[1]) if k[-1].isdigit() else 0)

    body = sheets.body
    cells = {p: sheets.frames(s[0], s[1]) for p, s in body.items()}
    cells["jump-start/land"] = cells["jump-land"][:1]
    raw = {p: [im for im, _ in c] for p, c in cells.items()}
    # ── escala por fila ──
    # Cada fila tiene un cuadro en guardia; se busca la escala con la que su CUERPO (la parte baja:
    # sin pelo, penacho ni cuernos, que ChatGPT dibuja distinto en cada bloque) encima mejor sobre el
    # de la guardia del Bloque 1. Al final todo se reescala para que la guardia mida GUARD_GAME_H.
    ref_im = raw["idle"][0]
    fits = {}
    for prefix, spec in body.items():
        ref = spec[4]
        if ref is None:
            continue
        im = raw[prefix][len(raw[prefix]) // 2] if ref == "median" else raw[prefix][ref]
        if prefix == "idle":
            fits[prefix] = 1.0
            continue
        fits[prefix] = ref_im.height / im.height
        if cfg.get("body_fit"):
            # Espía: su Bloque 1 trae el cabello mucho más voluminoso que el resto; medir el alto
            # total la dejaría más chica en esas animaciones. Se compara solo el cuerpo.
            iou, k = fit_body_scale(ref_im, im)
            if iou >= 0.55:
                fits[prefix] = k

    for prefix in cfg.get("same_scale", ()):
        fits[prefix] = 1.0  # bloque dibujado a la misma escala que el Bloque 1: sin ajuste
    for prefix, k in cfg.get("scale_fix", {}).items():
        fits[prefix] = fits.get(prefix, 1.0) * k  # ajustes medidos a ojo en la hoja de revisión

    def rel(prefix):
        if prefix == "jump-start/land":
            prefix = "jump-land"
        return fits[prefix] if prefix in fits else rel(SCALE_FROM[prefix])
    standing = [raw[p][body[p][4]].height * fits[p] for p in fits
                if isinstance(body[p][4], int) and body[p][3] == "ground" and p not in EXTRA_BODY]
    guard_h = cfg.get("guard_reference_px", float(np.median(standing)))
    guard_game_h = cfg["guard_h"](sheets) if callable(cfg.get("guard_h")) else GUARD_GAME_H
    base = guard_game_h * DENSITY / guard_h

    def row_scale(prefix):
        return base * rel(prefix)

    tiles, new_keys = {}, {}
    for prefix, images in raw.items():
        scale = row_scale(prefix)
        kind = body.get(prefix, body["jump-land"])[3]
        resized = [resize(im, scale) for im in images]
        lift = [round(off * scale) for _, off in cells[prefix]]
        ext = cfg["extend"].get(prefix)
        if ext:
            resized += [resized[-1]] * (ext - len(resized))
            lift += [lift[-1]] * (ext - len(lift))
        keys = [prefix] if prefix == "jump-start/land" else [f"{prefix}-{i + 1}" for i in range(len(resized))]
        for key, im, up in zip(keys, resized, lift):
            a = np.asarray(im.getchannel("A"))
            band = a[int(im.height * 0.75):]
            support = np.flatnonzero((band > 100).sum(0) >= 2)
            ox = int(np.median(support)) if len(support) else im.width // 2
            # En el suelo el ancla es la línea de suelo de la fila (un pie levantado no hunde el
            # cuerpo); en el aire, el borde inferior del dibujo (la física ya sube y baja).
            oy = im.height if kind == "air" else im.height + up
            tiles[key] = (im, ox, oy)
        new_keys[prefix] = keys

    # ── poses quietas: los pies no se mueven entre cuadros ──
    # El ancla sale de dónde pisan los pies; en guardia el personaje abre y cierra las piernas y
    # el cuerpo "avanzaba y regresaba". En estas filas cada cuadro se alinea con el primero por
    # la silueta de las piernas.
    for prefix in STILL_ROWS:
        if prefix not in raw:
            continue
        keys = [f"{prefix}-{i + 1}" for i in range(len(raw[prefix]))]
        keys = [k for k in keys if k in tiles]
        if len(keys) < 2:
            continue
        def legs(key):
            im, ox, oy = tiles[key]
            a = np.asarray(im.getchannel("A")) > 100
            band = a[max(0, oy - int(0.45 * oy)):oy]
            return band.sum(0).astype(float), ox
        ref, rox = legs(keys[0])
        for key in keys[1:]:
            prof, ox = legs(key)
            best, best_d = None, 0
            xs = np.arange(len(prof))
            for d in range(-40, 41):
                # con el ancla en ox + d, la columna x queda en la posición x - ox - d del mundo
                rx = xs - ox - d + rox
                ok = (rx >= 0) & (rx < len(ref))
                score = np.minimum(prof[ok], ref[rx[ok]]).sum()
                if best is None or score > best:
                    best, best_d = score, d
            im, ox, oy = tiles[key]
            tiles[key] = (im, ox + best_d, oy)

    finalized_tiles = {}
    if archived := cfg.get("finalized_sheet"):
        # Estas poses provienen de otra versión de la hoja de croma.
        # Conserva sus píxeles y anclas al empaquetar el atlas.
        sheet_path = src / archived
        geometry = json.loads(sheet_path.with_suffix(".json").read_text(encoding="utf-8"))
        with Image.open(sheet_path) as sheet:
            for key, frame in geometry.items():
                x, y, w, h = frame["src"]
                ox, oy = frame["origin"]
                finalized_tiles[key] = (sheet.crop((x, y, x + w, y + h)), ox, oy)
    # Los cuadros del cuerpo participan en los cálculos de las cajas de golpe.
    tiles.update({key: tile for key, tile in finalized_tiles.items() if key in tiles})

    # ── líneas de tiempo: los dibujos nuevos sobre los tiempos del Titán v1 ──
    def mapping(prefix):
        old, new = groups[prefix], new_keys[prefix]
        K, M = len(old), len(new)
        oa, na = anchors.get(prefix, (1, 1))
        oa, na = min(oa, K) - 1, min(na, M) - 1

        def old_pos(j):
            if M == 1 or K == 1:
                return 0.0
            if j <= na:
                return 0 if na == 0 else j * oa / na
            return oa + (j - na) * (K - 1 - oa) / max(1, M - 1 - na)
        nearest = [min(K - 1, max(0, round(old_pos(j)))) for j in range(M)]
        assigned = [[] for _ in range(K)]
        for j, i in enumerate(nearest):
            assigned[i].append(new[j])
        for i in range(K):
            if not assigned[i]:
                j = min(range(M), key=lambda j: abs(old_pos(j) - i))
                assigned[i] = [new[j]]
        return {old[i]: assigned[i] for i in range(K)}, nearest

    replacement, geometry_source = {}, {}
    for prefix in new_keys:
        if prefix in EXTRA_BODY:
            for key in new_keys[prefix]:
                geometry_source[key] = "idle-1"
            continue
        repl, nearest = mapping(prefix)
        replacement.update(repl)
        for j, key in enumerate(new_keys[prefix]):
            geometry_source[key] = groups[prefix][nearest[j]]

    animations = {}
    for anim, seq in old_anims.items():
        if anim.startswith("fx:") or anim in ("proj-fly", "proj-hit", "bonusPower1"):
            continue
        out = []
        for i, (key, delay) in enumerate(seq):
            poses = replacement[key]
            if i and key == seq[i - 1][0]:
                poses = poses[-1:]
            if delay <= 0:
                out.extend([[p, 1] for p in poses[:-1]])
                out.append([poses[-1], delay])
                continue
            ticks, rest = divmod(max(delay, len(poses)), len(poses))
            out.extend([[p, ticks + int(k < rest)] for k, p in enumerate(poses)])
        merged = []
        for key, delay in out:
            if merged and merged[-1][0] == key and merged[-1][1] > 0 and delay > 0:
                merged[-1][1] += delay
            else:
                merged.append([key, delay])
        animations[anim] = merged
    animations["idle"] = [[k, 5] for k in new_keys["idle"]]
    animations["walkForwards"] = [[k, 4] for k in new_keys["forwards"]]
    animations["walkBackwards"] = [[k, 4] for k in new_keys["backwards"]]
    animations["idleTurn"] = [[k, 2] for k in new_keys["idle-turn"]] + [[new_keys["idle-turn"][-1], -1]]
    animations["crouchTurn"] = [[k, 2] for k in new_keys["crouch-turn"]] + [[new_keys["crouch-turn"][-1], -1]]
    for anim, prefix in (("hurtHead", "hit-face"), ("hurtBody", "hit-stomach")):
        f = new_keys[prefix]
        animations[anim + "Light"] = [[f[1], 7], [f[2], 8], [f[3], 8], [f[4], 5], [f[4], -1]]
        animations[anim + "Medium"] = [[f[1], 6], [f[2], 10], [f[3], 10], [f[4], 7], [f[4], -1]]

    # ── geometría (cajas) ──
    def peak_box(prefix, old_box):
        """Caja de golpe medida sobre el dibujo de impacto: termina donde termina la extremidad."""
        im, ox, oy = tiles[f"{prefix}-{anchors[prefix][1]}"]
        a = np.asarray(im.getchannel("A")) > 100
        hx, hy, hw, hh = old_box
        if prefix in UPWARD:
            rows = np.flatnonzero(a.any(1))
            top = rows.min()
            cols = np.flatnonzero(a[top:top + 8 * DENSITY].any(0))
            cx = (cols.mean() - ox) / DENSITY
            return [round(cx - hw / 2), round((top - oy) / DENSITY - hh * 0.3), hw, hh]
        cols = np.flatnonzero(a.any(0))
        reach = (cols.max() + 1 - ox) / DENSITY
        if reach <= 12:
            return list(old_box)
        tip = a[:, max(0, cols.max() - 6 * DENSITY):cols.max() + 1]
        rows = np.flatnonzero(tip.any(1))
        cy = (rows.mean() - oy) / DENSITY
        return [round(reach + 2 - hw), round(cy - hh / 2), hw, hh]

    frames, peak = {}, {}
    for key, (im, ox, oy) in tiles.items():
        geo = {k: v for k, v in old_frames[geometry_source.get(key, key)].items()
               if k in ("push", "hurt", "hit")}
        geo = json.loads(json.dumps(geo))
        prefix = re.sub(r"-\d+$", "", key)
        if "hit" in geo and prefix in anchors:
            if prefix not in peak:
                peak[prefix] = peak_box(prefix, geo["hit"])
            geo["hit"] = list(peak[prefix])
        geo["pixelDensity"] = DENSITY
        frames[key] = geo

    # ── efectos superpuestos al cuerpo ──
    fx_tiles = {}
    display = cfg["fx_display"]
    for effect, (block, rows, _, bodies, anchor, dx, dy, size) in cfg["fx"].items():
        # El renderer dibuja el desfile de alebrijes a escala 1 y el resto de efectos del Titán y
        # del Alebrije a 1.5: el atlas debe ir con la misma escala o el efecto sale chico/corrido.
        disp = 1.0 if "alebrije-procession" in effect else display
        s = disp / DENSITY  # unidades del juego por píxel del atlas
        images = [im for im, _ in sheets.frames(block, rows)]
        factor = base * size / disp
        for i, im in enumerate(images):
            im = resize(im, factor)
            key = f"fx-{effect}-{i + 1}"
            p = i / max(1, len(images) - 1)
            ddx = dx[0] + (dx[1] - dx[0]) * p if isinstance(dx, tuple) else dx
            ddy = dy[0] + (dy[1] - dy[0]) * p if isinstance(dy, tuple) else dy
            if anchor == "left":
                ox, oy = -ddx / s, im.height / 2 - ddy / s
            elif anchor == "bottom":
                ox, oy = im.width / 2 - ddx / s, im.height - ddy / s
            else:
                ox, oy = im.width / 2 - ddx / s, im.height / 2 - ddy / s
            attached = False
            for body, start in bodies:
                body_key = f"{body}-{start + i}"
                if body_key in tiles:
                    animations.setdefault(f"fx:{body_key}", []).append([key, 1])
                    attached = True
            if attached:
                fx_tiles[key] = (im, round(ox), round(oy))
                frames[key] = {"push": [0, 0, 0, 0], "pixelDensity": DENSITY}

    # ── proyectiles (a densidad 1: el juego los escala aparte) ──
    proj_factor = base / DENSITY * cfg["proj_size"]
    for strength, (fly, hit) in cfg["proj"].items():
        suffix = f"-{strength}" if strength else ""
        for phase, parts in (("fly", fly), ("hit", hit)):
            steps = []
            images = [im for b, r in parts for im, _ in sheets.frames(b, [r])]
            for i, im in enumerate(images):
                im = resize(im, proj_factor)
                key = f"proj-{phase}{suffix}-{i + 1}"
                fx_tiles[key] = (im, im.width // 2, im.height // 2)
                frames[key] = {}
                steps.append([key, 2 if phase == "fly" else 3])
            animations[f"proj-{phase}{suffix}"] = steps

    # ── especiales, súper, poder extra y remate ──
    floral = new_keys["floral"]
    if original is None:  # Titán: tiempos de su plantilla
        bonus = []
        for i, key in enumerate(floral, 1):
            bkey = f"bonus-floral-{i}"
            frames[bkey] = json.loads(json.dumps(frames[key]))
            if i in (5, 6, 7):
                frames[bkey]["hit"] = [16, -82, 88, 66]
            tiles[bkey] = tiles[key]
            if f"fx:{key}" in animations:
                animations[f"fx:{bkey}"] = [x[:] for x in animations[f"fx:{key}"]]
            bonus.append([bkey, 2 if i <= 4 else 4])
        animations["bonusPower1"] = bonus + [[bonus[-1][0], -1]]
        events = json.loads(json.dumps(template["events"]))
        for strength, anim, prefix in (("light", "special1Light", "special-light"),
                                       ("medium", "special1Medium", "special-medium"),
                                       ("heavy", "special1Heavy", "special")):
            release = f"{prefix}-{anchors[prefix][1]}"
            events["projectile"][strength]["frame"] = next(
                i for i, (k, _) in enumerate(animations[anim]) if k == release)
    else:
        events = {"projectile": {}}
        for key in frames:  # las cajas de golpe de estos dibujos se fijan abajo
            if re.sub(r"-\d+$", "", key) in ("special-light", "special-medium", "special", "super", "floral"):
                frames[key].pop("hit", None)

        def set_hits(keys, anchor_idx, box, span, steps):
            """Caja en el cuadro de impacto y los siguientes hasta cubrir la ventana original."""
            if not box:
                return
            t, covered = 0, 0
            for i, (key, d) in enumerate(steps[:-1]):
                if i >= anchor_idx and covered < max(span, 1):
                    frames[key]["hit"] = list(box)
                    covered += max(d, 1)
        for anim, prefix, strength in SPECIALS:
            info = anim_info(original, anim, strength)
            keys = new_keys[prefix]
            a = anchors[prefix][1] - 1
            if info["event"]:
                steps = timed(keys, info["total"], a, info["event_t"])
                ev = dict(info["event"])
                ev["frame"] = a
                ev.pop("scale", None)
                events["projectile"][strength] = ev
            else:
                at = info["hit_t"] if info["hit_t"] is not None else info["total"] // 2
                steps = timed(keys, info["total"], a, at)
                box = info["box"]
                if box:
                    box = peak_box(prefix, box)
                set_hits(keys, a, box, info["span"], steps)
            animations[anim] = steps
        # súper
        info = anim_info(original, "superArt")
        a = anchors["super"][1] - 1
        # La súper de los JSON originales arrancaba muy lento (88-111 ticks, y el juego la reproduce
        # al doble) y su caja era de golpe corto: el rival se movía o quedaba fuera del alcance de
        # los cohetes/rayos que se ven en pantalla, y no recibía daño. SUPER_FIX la acelera y le da
        # una caja del tamaño del efecto visual.
        fix = SUPER_FIX.get(name, {})
        total = fix.get("total", info["total"])
        hit_t = fix.get("hit_t", info["hit_t"] or info["total"] // 2)
        box = [10, -100, fix["reach"], 100] if "reach" in fix else info["box"]
        steps = timed(new_keys["super"], total, a, hit_t)
        set_hits(new_keys["super"], a, box, fix.get("span", max(info["span"], 12)), steps)
        animations["superArt"] = steps
        # remate (fatality) y poder extra con los dibujos del remate
        a = anchors["floral"][1] - 1
        info = anim_info(original, "fatality")
        steps = timed(floral, info["total"], a, info["hit_t"] or info["total"] // 2)
        set_hits(floral, a, info["box"], info["span"], steps)
        animations["fatality"] = steps
        info = anim_info(original, "bonusPower1")
        bonus_keys = []
        for i, key in enumerate(floral, 1):
            bkey = f"bonus-floral-{i}"
            frames[bkey] = json.loads(json.dumps(frames[key]))
            frames[bkey].pop("hit", None)
            tiles[bkey] = tiles[key]
            if f"fx:{key}" in animations:
                animations[f"fx:{bkey}"] = [x[:] for x in animations[f"fx:{key}"]]
            bonus_keys.append(bkey)
        steps = timed(bonus_keys, info["total"], a, info["hit_t"] or info["total"] // 2)
        set_hits(bonus_keys, a, info["box"], info["span"], steps)
        animations["bonusPower1"] = steps

    # ── transformación (Titán → Alebrije): BONUS_POWER_2 ──
    if "transform" in new_keys:
        keys = new_keys["transform"]
        animations["bonusPower2"] = [[k, cfg.get("transform_ticks", 4)] for k in keys] + [[keys[-1], -1]]
        for key in keys:
            frames[key].pop("hit", None)
    # ── especiales cuerpo a cuerpo propios (Alebrije) ──
    for prefix, box in cfg.get("melee", {}).items():
        anchor_idx = anchors[prefix][1] - 1
        peak_box_now = peak_box(prefix, box)
        for key in new_keys[prefix][anchor_idx:anchor_idx + 3]:
            frames[key]["hit"] = list(peak_box_now)
    for strength in cfg.get("drop_events", []):
        events["projectile"].pop(strength, None)
    for strength, offset in cfg.get("event_offset", {}).items():
        if strength in events["projectile"]:
            events["projectile"][strength]["offset"] = list(offset)

    # ── cuadros que vienen cortados en la hoja de ChatGPT: se usa otro dibujo en su lugar ──
    for bad, good in cfg.get("alias", {}).items():
        for seq in animations.values():
            for step in seq:
                if step[0] == bad:
                    step[0] = good
        if f"fx:{bad}" in animations and f"fx:{good}" not in animations:
            animations[f"fx:{good}"] = animations.pop(f"fx:{bad}")
        tiles.pop(bad, None)
        frames.pop(bad, None)

    # ── atlas ──
    all_tiles = {**tiles, **fx_tiles}
    if finalized_tiles.keys() - all_tiles.keys():
        raise ValueError(f"{archived}: recortes para cuadros inexistentes")
    all_tiles.update(finalized_tiles)
    unique = {}
    for key, (im, _, _) in all_tiles.items():
        unique.setdefault(id(im), im)
    order = sorted(unique.items(), key=lambda kv: -kv[1].height)
    x = y = shelf = 0
    pos = {}
    for ident, im in order:
        w, h = im.width + PAD, im.height + PAD
        if x + w > ATLAS_W:
            x, y, shelf = 0, y + shelf, 0
        pos[ident] = (x + PAD // 2, y + PAD // 2)
        x += w
        shelf = max(shelf, h)
    height = y + shelf
    height += height % 2
    atlas = Image.new("RGBA", (ATLAS_W, height), (0, 0, 0, 0))
    for ident, im in unique.items():
        atlas.alpha_composite(im, pos[ident])
    for key, (im, ox, oy) in all_tiles.items():
        px, py = pos[id(im)]
        frames.setdefault(key, {})
        frames[key]["src"] = [px, py, im.width, im.height]
        frames[key]["origin"] = [ox, oy]

    data = {"frames": frames, "animations": animations, "events": events,
            "uniformAtlasVersion": template.get("uniformAtlasVersion", 3)}
    for anim, seq in animations.items():
        for key, _ in seq:
            assert key in frames and "src" in frames[key], (anim, key)

    assets = ASSETS if output is None else output
    (assets / "IMAGES").mkdir(parents=True, exist_ok=True)
    (assets / "DATA").mkdir(parents=True, exist_ok=True)
    # La verificación compara píxeles y no necesita la compresión más lenta.
    encoding = {"lossless": True, "method": 6 if output is None else 2}
    atlas.save(assets / f"IMAGES/{cfg['title']}.webp", **encoding)
    if cfg.get("half_atlas"):
        atlas.resize((ATLAS_W // 2, height // 2), Image.Resampling.LANCZOS).save(
            assets / f"IMAGES/{cfg['title']}_half.webp", **encoding)
    (assets / f"DATA/{cfg['data']}.json").write_text(
        json.dumps(data, separators=(",", ":")), encoding="utf-8")
    if output is None:
        review(data, atlas, src / "revision_importacion.png", display)
    print(f"{name}: atlas {ATLAS_W}x{height}, {len(frames)} cuadros, {len(animations)} animaciones")
    return data, atlas


def review(data, atlas, path, display):
    """Hoja de revisión: cada animación en una fila, a tamaño de juego, con su línea de suelo."""
    names = ["idle", "walkForwards", "walkBackwards", "run", "jumpUp", "jumpForwards", "crouchDown",
             "idleTurn", "dashForward", "lightPunch", "mediumPunch", "heavyPunch", "lightKick",
             "mediumKick", "heavyKick", "longKick", "overhead", "crouchPunch", "crouchKick",
             "crouchHeavyPunch", "sweep", "airPunch", "airKick", "blockHigh", "parryHigh", "counter",
             "grab", "throw", "powerGrab", "powerThrow", "hurtHeadLight", "hurtBodyLight", "stun",
             "ko", "getUp", "special1Light", "special1Medium", "special1Heavy", "superArt",
             "bonusPower1", "fatality", "victory", "taunt"]
    cell = 150
    rows = []
    for anim in names:
        seq, seen = [], set()
        for key, _ in data["animations"].get(anim, []):
            if key not in seen:
                seen.add(key)
                seq.append(key)
        rows.append((anim, seq[:14]))
    sheet = Image.new("RGBA", (14 * cell, len(rows) * cell), (40, 40, 55, 255))
    draw = ImageDraw.Draw(sheet)
    for r, (anim, seq) in enumerate(rows):
        base_y = r * cell + cell - 18
        for c, key in enumerate(seq):
            anchor_x = c * cell + cell // 2
            layers = [(key, 1.0)]
            for k, _ in data["animations"].get(f"fx:{key}", []):
                layers.append((k, 1.0 if "alebrije" in k else display))
            for lk, disp in layers:
                f = data["frames"][lk]
                x, y, w, h = f["src"]
                d = f.get("pixelDensity", 1)
                im = atlas.crop((x, y, x + w, y + h))
                k = disp / d
                im = im.resize((max(1, round(w * k)), max(1, round(h * k))), Image.Resampling.LANCZOS)
                sheet.alpha_composite(im, (round(anchor_x - f["origin"][0] * k),
                                           round(base_y - f["origin"][1] * k)))
            hit = data["frames"][key].get("hit")
            if hit:
                draw.rectangle([anchor_x + hit[0], base_y + hit[1], anchor_x + hit[0] + hit[2],
                                base_y + hit[1] + hit[3]], outline=(255, 60, 60, 255))
        draw.line([(0, base_y), (14 * cell, base_y)], fill=(90, 90, 110, 255))
        draw.text((4, r * cell + 2), anim, fill=(255, 230, 120, 255))
    sheet.convert("RGB").save(path)


if __name__ == "__main__":
    for who in (sys.argv[1:] or list(CHARS)):
        build(who)
