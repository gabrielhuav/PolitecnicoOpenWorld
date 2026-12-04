"""Import the 14 new Militar Futurista sheets in their original sequence."""
import json
import re
from statistics import median

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import binary_propagation

from import_titan_bienestar import (
    ASSETS, COMBAT_GUARD_HEIGHT, PROJECT, complete_body_row, pack_compact_atlas, resize_combat_sprite, split_row,
)

SOURCE = PROJECT.parent / "newSFAssets/MilitarFuturista"

# Row boundaries follow the drawings, including sheets with short effect rows.
SHEETS = {
    "a1": ([0, 194, 384, 577, 768, 950, 1130, 1335, 1500, 1687, 1885, 2079],
           [4]*11, "idle walkForwards walkBackwards dashForward dashBackward run "
           "crouchEntry crouch crouchExit idleTurn crouchTurn"),
    "b1": ([0, 181, 368, 548, 744], [13]*4,
           "lightPunch mediumPunch heavyPunch overhead"),
    "b2": ([0, 177, 350, 536, 724], [11, 11, 14, 14],
           "lightKick mediumKick heavyKick longKick"),
    "c1": ([0, 126, 248, 393, 510, 660, 823], [12]*6,
           "crouchPunch crouchKick crouchHeavyPunch sweep airPunch airKick"),
    "c2": ([0, 252, 507, 766, 1024], [8]*4,
           "blockHigh blockLow parryHigh parryLow"),
    "d1": ([0, 415, 724], [18, 6], "special1Light lightEffects"),
    "d2": ([0, 223, 345, 546, 724], [17, 3, 5, 3],
           "special1Medium mediumFlash mediumTravel mediumImpact"),
    "d3": ([0, 223, 345, 546, 724], [17, 3, 5, 3],
           "special1Heavy heavyFlash heavyTravel heavyImpact"),
    "d4": ([0, 173, 333, 524, 659, 809], [12, 12, 12, 12, 12],
           "superStart superRush superFinish superFlight superImpact"),
    "d5": ([0, 145, 294, 443, 595, 741, 892, 1030, 1199], [10]*8,
           "grab grabMiss throw counter counterMiss powerGrab powerGrabMiss powerThrow"),
    "d6": ([0, 202, 324, 454, 593, 724], [18, 4, 4, 4, 4],
           "fatality fatalityCharge fatalityTravel fatalityImpact fatalityFade"),
    "e1": ([0, 160, 311, 471, 631, 783, 939, 1080, 1254], [8]*8,
           "hurtHead hurtBody stun hurtCrouch ko thrown down getUp"),
    "e2": ([0, 201, 400, 591, 793], [10, 10, 10, 10],
           "victory taunt idleRelaxed talk"),
    "Salto": ([0, 214, 424, 630, 833, 1041, 1254], [6]*6,
              "jumpPrepare jumpStart jumpUp jumpForwards jumpBackwards jumpLand"),
}
SHORT_ROWS = {
    ("b2", 1): 1770, ("b2", 2): 1770,
    ("d1", 2): 710,
    ("d2", 2): 360, ("d2", 3): 635, ("d2", 4): 360,
    ("d3", 2): 360, ("d3", 3): 635, ("d3", 4): 360,
    **{("d6", row): 480 for row in range(2, 6)},
}
# Uneven columns in these rows require cuts at the actual transparent gaps.
COLUMN_CUTS = {
    ("d4", 4): (0, 158, 320, 480, 650, 785, 940, 1105, 1300, 1445, 1590, 1767, 1942),
    ("d4", 5): (0, 116, 250, 423, 540, 665, 809, 1005, 1198, 1387, 1579, 1762, 1942),
}
EFFECTS = {
    "lightEffects", "mediumFlash", "mediumTravel", "mediumImpact", "heavyFlash",
    "heavyTravel", "heavyImpact", "superFlight", "superImpact", "fatalityCharge",
    "fatalityTravel", "fatalityImpact", "fatalityFade",
}
ATTACKS = {
    "lightPunch": (4, 6, [12, -69, 49, 20]),
    "mediumPunch": (4, 7, [15, -68, 57, 20]),
    "heavyPunch": (5, 8, [16, -70, 64, 24]),
    "overhead": (6, 8, [12, -76, 55, 38]),
    "lightKick": (5, 7, [12, -59, 61, 22]),
    "mediumKick": (5, 7, [12, -61, 64, 24]),
    "heavyKick": (5, 8, [12, -78, 65, 39]),
    "longKick": (6, 9, [16, -57, 74, 22]),
    "crouchPunch": (4, 7, [12, -40, 53, 18]),
    "crouchKick": (4, 8, [12, -22, 62, 18]),
    "crouchHeavyPunch": (5, 8, [12, -82, 49, 42]),
    "sweep": (4, 8, [12, -25, 68, 20]),
    "airPunch": (4, 8, [12, -61, 55, 24]),
    "airKick": (4, 8, [12, -54, 62, 24]),
    "grab": (4, 7, [10, -64, 50, 28]),
    "powerGrab": (5, 8, [10, -66, 54, 30]),
}
MOVEMENT_TICKS = {"idle": 6, "walkForwards": 5, "walkBackwards": 5}
LOOPS = {"idle", "walkForwards", "walkBackwards", "run", "crouch",
         "jumpUp", "jumpForwards", "jumpBackwards", "airPunch", "airKick"}


def open_sheet(path):
    pixels = np.array(Image.open(path).convert("RGBA"))
    alpha = pixels[:, :, 3]
    if path.stem == "d2":
        rgb = pixels[:, :, :3]
        # The gray backdrop and silver armor share colors. Remove backdrop
        # reachable from the sheet edges; retain enclosed helmet highlights.
        neutral = (np.ptp(rgb, axis=2) <= 22) & (rgb.min(axis=2) >= 140)
        seed = np.zeros_like(neutral)
        seed[[0, -1], :] = neutral[[0, -1], :]
        seed[:, [0, -1]] = neutral[:, [0, -1]]
        alpha[binary_propagation(seed, mask=neutral)] = 0
    alpha[alpha < 24] = 0
    return Image.fromarray(pixels)


def build():
    frames, animations, tiles = {}, {}, {}
    geometry = json.loads((ASSETS / "DATA/titan_bienestar.json").read_text(encoding="utf8"))
    counts = {}
    for sheet, (bounds, counts_by_row, names) in SHEETS.items():
        image = open_sheet(SOURCE / f"{sheet}.png")
        strips = []
        for row, (top, bottom, count, name) in enumerate(
            zip(bounds[:-1], bounds[1:], counts_by_row, names.split(), strict=True), 1
        ):
            try:
                cuts = COLUMN_CUTS.get((sheet, row))
                poses = None
                if sheet in ("a1", "b1", "c1", "c2"):
                    poses = complete_body_row(image, 0, top, image.width, bottom, count)
                if poses is None:
                    poses = split_row(image, top, bottom, count, x1=SHORT_ROWS.get((sheet, row)),
                                  body_only=sheet in ("b2", "d5") or (sheet == "d1" and row == 1),
                                  explicit_cuts=cuts)
            except ValueError as error:
                raise ValueError((sheet, row, error)) from error
            strips.append((name, poses))
        standing = median(pose.height for pose in strips[0][1][:3])
        if sheet == "e1":
            standing = strips[0][1][0].height
        # C1 opens in a crouch, not the neutral standing guard.
        scale = COMBAT_GUARD_HEIGHT * (64 / 78 if sheet == "c1" else 1) / standing
        counts[sheet] = sum(counts_by_row)
        for name, poses in strips:
            steps = []
            for index, pose in enumerate(poses, 1):
                w, h = (max(1, round(v * scale)) for v in pose.size)
                key = f"{name}-{index}"
                tiles[key] = resize_combat_sprite(pose, (w, h), sharpen=name not in EFFECTS)
                if name in EFFECTS:
                    frames[key] = {"origin": [w//2+1, h//2+1]}
                else:
                    crouched = name.startswith("crouch") or name in ("sweep", "blockLow", "parryLow", "hurtCrouch")
                    base = geometry["frames"]["crouch-3" if crouched else "idle-1"]
                    # Ignore horizontal exhaust and sparks when finding the body axis.
                    pixels = np.asarray(pose)
                    r, g, b, alpha = pixels.transpose(2, 0, 1)
                    body = (alpha > 100) & (b >= r) & (g >= r) & (g < 175)
                    ys, xs = np.nonzero(body)
                    axis = round(float(np.median(xs)) * scale) if xs.size else w//2
                    foot = round(float(np.quantile(ys, 0.995)) * scale) if ys.size and name.startswith("jump") else h-1
                    frames[key] = {"origin": [axis+1, foot+1], "push": base["push"], "hurt": base["hurt"]}
                    if name in ATTACKS:
                        start, end, hit = ATTACKS[name]
                        if start <= index <= end:
                            frames[key]["hit"] = hit
                if sheet == "d4":
                    tiles[key] = resize_combat_sprite(pose, (2*w, 2*h), sharpen=name not in EFFECTS)
                    frames[key]["origin"] = [2*offset - 1 for offset in frames[key]["origin"]]
                    frames[key]["pixelDensity"] = 2
                ticks = 3
                if name in EFFECTS or name in ATTACKS or name.startswith("jump"):
                    ticks = 2
                if name in ("lightPunch", "lightKick", "jumpPrepare"):
                    ticks = 1
                steps.append([key, ticks])
            animations[name] = steps
    animations["jumpStart"] = animations["jumpPrepare"] + animations["jumpStart"]
    animations["crouchDown"] = animations["crouchEntry"].copy()
    for attempt, miss in (("grab", "grabMiss"), ("counter", "counterMiss"), ("powerGrab", "powerGrabMiss")):
        animations[attempt] += animations[miss]
    animations["getUp"] = animations["down"] + animations["getUp"]
    animations["crouchUp"] = animations["crouchExit"]
    for area in ("Head", "Body"):
        for strength in ("Light", "Medium", "Heavy"):
            animations[f"hurt{area}{strength}"] = animations[f"hurt{area}"]
    animations["superArt"] = sum((animations[n] for n in ("superStart", "superRush", "superFinish")), [])

    # The first effect pose is at the chest. Travel advances horizontally
    # before impact and the dissipating particles stay at the point of contact.
    layers = (
        ("special1Medium", "mediumFlash", 5, 27, 27, -41),
        ("special1Heavy", "heavyFlash", 5, 27, 27, -41),
        ("superArt", "superFlight", 13, 27, 66, -41),
        ("superArt", "superImpact", 25, 66, 66, -41),
        ("fatality", "fatalityCharge", 4, 26, 26, -41),
        ("fatality", "fatalityTravel", 8, 26, 61, -41),
        ("fatality", "fatalityImpact", 12, 61, 61, -41),
        ("fatality", "fatalityFade", 16, 61, 61, -41),
    )
    for attack, effects, start, first_x, last_x, y in layers:
        track = animations[attack]
        cue = animations[effects]
        while len(track) < start + len(cue):
            track.append(track[-1].copy())
        for offset, (effect, _) in enumerate(cue):
            index = start + offset
            body, duration = track[index]
            if f"fx:{body}" in animations:
                body_copy = f"{body}-{effect}"
                frames[body_copy] = frames[body].copy()
                tiles[body_copy] = tiles[body]
                track[index] = [body_copy, duration]
                body = body_copy
            key = f"{effect}-layer"
            x = round(first_x + (last_x - first_x) * offset / max(1, len(cue) - 1))
            ox, oy = frames[effect]["origin"]
            density = frames[effect].get("pixelDensity", 1)
            frames[key] = {"origin": [ox-density*round(x * 100/78), oy-density*round(y * 100/78)],
                           "pixelDensity": density}
            tiles[key] = tiles[effect]
            animations[f"fx:{body}"] = [[key, 1]]
            if effects in ("superImpact", "fatalityImpact") and 0 <= offset < 3:
                frames[body]["hit"] = [12, -70, round(last_x * 100 / 78), 45]

    # Reuse the charge poses while giving the extra attack its own contact window.
    bonus = []
    for index, (body, ticks) in enumerate(animations["superRush"], 1):
        key = f"bonusRush-{index}"
        frames[key] = frames[body].copy()
        if 4 <= index <= 8:
            frames[key]["hit"] = [14, -77, 75, 62]
        tiles[key] = tiles[body]
        bonus.append([key, ticks])
        if f"fx:{body}" in animations:
            animations[f"fx:{key}"] = animations[f"fx:{body}"].copy()
    animations["bonusPower1"] = bonus

    # Runtime considers entering the last step completion. Give the last
    # source drawing its full duration before the explicit terminator.
    model = PROJECT / "shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/domain/models/streetfighter/SfModels.kt"
    state_keys = set(re.findall(r'^\s+[A-Z][A-Z_0-9]+\("([a-z][A-Za-z0-9]+)"', model.read_text(encoding="utf8"), re.M))
    for state in (state_keys & animations.keys()) - LOOPS:
        last = animations[state][-1][0]
        animations[state] = animations[state] + [[last, -1]]

    for strength, fly, hit in (
        ("light", animations["lightEffects"][:3], animations["lightEffects"][3:]),
        ("medium", animations["mediumTravel"], animations["mediumImpact"]),
        ("heavy", animations["heavyTravel"], animations["heavyImpact"]),
    ):
        animations[f"proj-fly-{strength}"] = fly
        animations[f"proj-hit-{strength}"] = hit

    # Tiempos del ciclo de idle/caminar (ticks de 1/60 s). Con 4 cuadros a 3 ticks el ciclo duraba
    # 200 ms y se veia tembloroso, sobre todo en gama baja (logica a 30 Hz).
    for name, ticks in MOVEMENT_TICKS.items():
        animations[name] = [[key, ticks if delay > 0 else delay] for key, delay in animations[name]]

    atlas, rectangles = pack_compact_atlas(tiles, 2560, 2560)
    for key, rect in rectangles.items():
        frames[key]["src"] = rect

    assert len({tuple(rect) for rect in rectangles.values()}) == sum(counts.values())
    assert all(key in frames for sequence in animations.values() for key, _ in sequence)
    events = {"projectile": {
        strength: {"frame": frame, "offset": [34, -52], "scale": 78 / COMBAT_GUARD_HEIGHT}
        for strength, frame in (("light", 12), ("medium", 8), ("heavy", 8))
    }}
    playable = {key for state in state_keys & animations.keys() for key, _ in animations[state]}
    visible = {id(tiles[key]) for key in playable}
    visible.update(id(tiles[effect]) for key in playable for effect, _ in animations.get(f"fx:{key}", ()))
    visible.update(id(tiles[key]) for name, steps in animations.items()
                   if name.startswith(("proj-fly-", "proj-hit-")) for key, _ in steps)
    assert visible == {id(tile) for tile in tiles.values()}, "Source frames missing from playable states and effects"
    atlas.save(ASSETS / "IMAGES/MilitarFuturista.webp", lossless=True)
    (ASSETS / "DATA/militar_futurista.json").write_text(
        json.dumps({"frames": frames, "animations": animations, "events": events},
                   separators=(",", ":")), encoding="utf8"
    )
    preview = Image.new("RGB", (18*105+150, sum(len(v[1]) for v in SHEETS.values())*112), "#262630")
    draw = ImageDraw.Draw(preview)
    row = 0
    for sheet, (_, counts_by_row, names) in SHEETS.items():
        for name, count in zip(names.split(), counts_by_row, strict=True):
            draw.text((8, row*112+45), f"{sheet} / {name} ({count})", fill="white")
            for index in range(1, count+1):
                tile = tiles[f"{name}-{index}"].copy()
                tile.thumbnail((101, 102))
                preview.paste(tile, (150+(index-1)*105+(105-tile.width)//2,
                                    row*112+105-tile.height), tile)
            row += 1
    preview.save(SOURCE / "MilitarFuturista_Hoja_Completa.png")
    preview_specials(animations, frames, tiles)
    from arrange_combat_atlases import arrange
    arrange("MilitarFuturista")


def preview_specials(animations, frames, tiles):
    tracks = []
    for strength in ("light", "medium", "heavy"):
        tracks.extend((f"special1{strength.title()}", f"proj-fly-{strength}", f"proj-hit-{strength}"))
    tracks.extend(("superArt", "fatality"))
    rows = []
    for name in tracks:
        sequence = [key for key, ticks in animations[name] if ticks > 0]
        for index in range(0, len(sequence), 8):
            rows.append((name, index, sequence[index:index+8]))
    preview = Image.new("RGBA", (8*180, len(rows)*130), "#23232d")
    draw = ImageDraw.Draw(preview)
    for row, (name, index, sequence) in enumerate(rows):
        for column, key in enumerate(sequence):
            x, y = column*180, row*130
            draw.text((x+8, y+7), f"{name} {index+column+1:02}", fill="white")
            anchor = (x+90, y+65) if name.startswith("proj-") else (x+52, y+122)
            layers = [effect for effect, _ in animations.get(f"fx:{key}", ())]
            for sprite in [key, *layers]:
                ox, oy = frames[sprite]["origin"]
                tile = tiles[sprite]
                density = frames[sprite].get("pixelDensity", 1)
                if density > 1:
                    tile = tile.resize((tile.width//density, tile.height//density), Image.Resampling.LANCZOS)
                preview.alpha_composite(tile, (anchor[0]-(ox-1)//density, anchor[1]-(oy-1)//density))
    preview.save(SOURCE / "MilitarFuturista_Especiales_Fotograma_a_Fotograma.png")


if __name__ == "__main__":
    build()


