"""Build the Espia Asiatica combat atlas from the supplied source sheets."""
import json
from pathlib import Path
from statistics import median

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import find_objects, label

from import_alebrije_espiritual import transparent_seam
from import_titan_bienestar import (
    ASSETS, COMBAT_GUARD_HEIGHT, PROJECT, assign_connected_ink, keep_body, resize_combat_sprite, sampled_rect_size,
)

SOURCE = PROJECT.parent / "newSFAssets/EspiaAsiatica"
# Start/end coordinates exclude the blank part of short strips.
SHEETS = {
    0: ([0,211,411,637,812,998,1218,1402], [
        ("dashForward",11),("dashBackward",11),("crouchDown",8),
        ("crouch",8),("crouchUp",8),("idleTurn",10),("crouchTurn",10)]),
    1: ([0,297,564,842,1104,1402], [
        ("idle",12),("walkForwards",12),("walkBackwards",12),("run",13),("runBrake",10)]),
    2: ([0,146,325,481,641,801,916,1024], [
        ("jumpPrepare",8,95,1125),("jumpStart",11,88,1360),("jumpForwards",12,63,1482),
        ("jumpBackwards",12,53,1415),("jumpUp",7,112,897),("jumpLand",6,110,885),
        ("jumpRecover",7,86,927)]),
    3: ([0,220,437,658,887], [
        ("lightKick",12),("mediumKick",11),("heavyKick",11),("longKick",12)]),
    4: ([0,195,376,557,728,896,1024], [
        ("blockHigh",10),("blockLow",10),("parryHigh",10),("parryLow",10),
        ("evade",10),("lowRecover",10)]),
    5: ([0,186,362,539,724,887], [
        ("palmStrike",11),("elbowStrike",11),("roundhouse",12),
        ("spinKick",12),("punchCombo",14)]),
    6: ([0,192,397,585,810,1024], [
        ("airPunch",10),("airHeavyPunch",10),("airKick",10),
        ("airHighKick",10),("airSpinKick",10)]),
    7: ([0,180,350,522,700,887], [
        ("crouchPunch",9),("crouchKick",9),("crouchHeavyPunch",9),
        ("sweep",9),("lowSweep",9)]),
    8: ([0,221,443,659,783,887], [
        ("lightStart",8),("lightRush",8),("lightFinish",9),("dashFlash",8,34,1198),
        ("dashFade",9,24,1300)]),
    9: ([0,216,490,692,794,887], [
        ("heavyStart",13),("heavyDrop",12),("heavyFinish",11),("groundCrack",10),
        ("groundDebris",12)]),
    10: ([0,193,385,588,769,887], [
        ("mediumStart",11),("mediumCharge",10),("mediumFinish",9),("vortex",10),
        ("vortexFade",16)]),
    11: ([0,160,337,507,682], [
        ("superStart",12),("superCharge",12),("superBlast",12),("superFinish",12)]),
    12: ([0,125,252,380,507,637,764,893,1024], [
        ("grab",10),("counter",10),("grabHold",10),("throw",10),("grabMiss",10),
        ("counterMiss",10),("powerGrab",10),("powerThrow",10)]),
    13: ([0,103,199,283,377,454,541,623,737,808,925,1024], [
        ("rgbCharge",12),("circuits",12),("laser",11),("hexagons",12),("pixels",12),
        ("shockwave",12),("sparks",12),("explosion",11),("expansion",10),
        ("dispersal",11),("dissolve",12)]),
    14: ([0,185,369,555,728,887], [
        ("victory",12),("taunt",12),("idleRelaxed",11),("talk",12),("intro",10)]),
    15: ([0,217,420,633,843,1020,1203,1402], [
        ("hurtHeadLight",10),("hurtBodyLight",10),("hurtHeadHeavy",11),("stun",12),
        ("hurtCrouch",9),("hurtBodyMedium",10),("hurtAir",10)]),
    18: ([0,218,424,535,602,665,795,887], [
        ("rayStart",9,8,1701),("rayFire",10),("rayCharge",14),("rayTravel",9,33,1695),
        ("rayTrail",8,18,1690),("rayImpact",11,46,1718),("rayFade",12,55,1575)]),
    17: ([0,241,468,670,887], [("lightPunch",11),("mediumPunch",10),("heavyPunch",12),("overhead",12)]),
    16: ([0,219,404,609,784,924,1036,1194,1366,1491], [
        ("loseBalance",6),("knockBack",6),("fallAir",6),("fallGround",6),
        ("bounce",6),("down",6),("thrown",6),("getUp",6),("koEnd",6)]),
}
# Gaps measured on the half-resolution source proofs. Wider silhouettes
# (extended limbs and energy arcs) need more space than the guard drawings.
CUTS = {
    "knockBack": [83, 158, 243, 325, 418],
    "airKick": [77, 153, 230, 324, 411, 487, 555, 622, 685],
    "airHeavyPunch": [76, 149, 234, 329, 419, 500, 564, 630, 689],
    "taunt": [91, 158, 222, 286, 347, 420, 501, 579, 652, 725, 789],
    "intro": [92, 162, 252, 343, 422, 519, 607, 683, 768],
    "rayTrail": [80,139,211,310,421,543,661],
    "vortex": [65,145,231,323,419,518,618,714,808],
    "laser": [53,108,173,241,308,376,456,548,636,703],
    "circuits": [56,109,168,233,303,372,442,510,579,657,716],
    "shockwave": [58,113,171,237,306,373,436,510,575,641,708],
    "explosion": [52,112,171,239,307,384,459,536,616,681],
    "expansion": [55,106,171,242,328,419,519,619,701],
    "run": [44,85,128,169,212,257,301,344,388,433,476,517],
    "palmStrike": [88,157,235,315,400,484,581,667,737,809],
    "elbowStrike": [87,171,252,332,409,492,571,651,732,810],
    "roundhouse": [88,157,228,304,382,475,555,631,692,754,813],
    "spinKick": [88,151,224,300,370,448,538,619,690,755,813],
    "punchCombo": [77,137,200,260,321,386,449,517,580,644,701,758,817],
    "crouchPunch": [90,177,272,375,475,577,681,782,],
    "crouchKick": [89,177,274,372,478,569,680,782],
    "crouchHeavyPunch": [94,176,270,363,460,565,681,782],
    "sweep": [92,173,273,370,472,591,694,790],
    "lowSweep": [91,174,271,374,480,589,689,787],
    "jumpForwards": [81,136,190,243,298,355,414,478,540,609,685],
    "jumpBackwards": [79,132,185,232,288,345,402,461,523,585,646],
    "lightKick": [87,160,229,303,383,462,541,611,681,750,814],
    "mediumKick": [92,170,244,322,400,489,579,655,732,807],
    "heavyKick": [91,167,254,345,433,526,616,685,748,813],
    "longKick": [87,163,232,304,380,460,536,611,684,748,815],
    "heavyPunch": [77,144,221,295,376,445,533,610,677,742,810],
    "lightFinish": [111,217,330,450,549,639,721,801],
    "mediumCharge": [77,156,234,309,392,489,587,687,789],
    "mediumFinish": [109,211,308,404,504,589,686,781],
    "heavyDrop": [76,139,209,278,355,427,500,569,650,726,804],
    "heavyFinish": [85,161,235,319,426,513,601,674,751,821],
    "rayStart": [87,172,261,352,448,540,642,744],
    "rayFire": [96,211,322,422,513,599,670,744,817],
    "rayTravel": [56,103,164,247,348,459,591,718],
    "rayImpact": [68,126,186,253,362,458,555,650,727,794],
    "rayCharge": [50,103,159,222,287,358,430,508,581,654,716,781,833],
    "grab": [79,151,240,322,407,494,579,647,709],
    "counter": [79,151,241,319,402,489,578,643,707],
    "grabHold": [78,151,231,316,402,492,577,647,709],
    "throw": [78,151,227,309,401,489,578,653,711],
    "powerGrab": [78,150,238,313,392,485,580,650,707],
    "powerThrow": [77,149,225,305,393,483,568,645,706],
}
FX = {"dashFlash","dashFade","groundCrack","groundDebris","vortex","vortexFade",
      "rgbCharge","circuits","laser","hexagons","pixels","shockwave","sparks",
      "explosion","expansion","dispersal","dissolve","rayCharge","rayTravel","rayTrail",
      "rayImpact","rayFade"}
ATTACKS = {
    "lightPunch": (5,7,[12,-64,48,19]), "mediumPunch": (4,7,[14,-65,58,20]),
    "heavyPunch": (5,8,[12,-72,65,30]), "overhead": (4,7,[12,-64,48,48]),
    "lightKick": (6,7,[15,-62,67,22]), "mediumKick": (5,7,[15,-63,68,23]),
    "heavyKick": (5,7,[12,-67,72,30]), "longKick": (5,7,[12,-83,69,49]),
    "crouchPunch": (4,7,[10,-40,53,20]), "crouchKick": (4,7,[12,-26,65,21]),
    "crouchHeavyPunch": (4,7,[12,-78,52,46]), "sweep": (4,7,[12,-24,73,21]),
    "airPunch": (4,6,[12,-58,61,24]), "airKick": (4,6,[12,-51,68,25]),
    "grab": (4,6,[10,-66,43,29]), "powerGrab": (4,6,[10,-64,46,29]),
    "lightFinish": (2,5,[10,-76,75,53]), "heavyFinish": (3,6,[4,-39,84,37]),
    "superBlast": (2,8,[12,-91,135,63]),
}
LOOPS = {"idle","walkForwards","walkBackwards","run","crouch","stun",
         "jumpUp","jumpForwards","jumpBackwards","idleRelaxed"}
LOCOMOTION = {"walkForwards", "walkBackwards", "run", "dashForward", "dashBackward", "runBrake"}
QUICK_ATTACKS = {
    "lightPunch", "mediumPunch", "heavyPunch", "overhead", "lightKick", "mediumKick",
    "heavyKick", "longKick", "crouchPunch", "crouchKick", "crouchHeavyPunch",
    "sweep", "airPunch", "airKick",
}
STANDING = [[2,-96,20,24],[-16,-74,37,43],[-19,-32,40,32]]
CROUCHED = [[5,-57,20,21],[-15,-45,40,23],[-18,-25,43,25]]


def keep_connected_poses(alpha, owners):
    """Keep silhouettes together when a seam crosses a small part of a pose."""
    components, _ = label(alpha >= 80, structure=np.ones((3, 3)))
    for index, bounds in enumerate(find_objects(components), 1):
        component = components[bounds] == index
        assignments = owners[bounds]
        counts = np.bincount(assignments[component])
        primary = counts.argmax()
        if np.count_nonzero(counts) == 2 and counts[primary] >= 0.7 * counts.sum():
            assignments[component] = primary


def split_poses(pixels, count, cuts, effect=False):
    alpha = pixels[..., 3]
    height, width = alpha.shape
    pitch = width / count
    radius = round(pitch * (0.15 if cuts else 0.20))
    columns = np.arange(width)[None, :]
    owners = np.zeros((height, width), dtype=np.intp)
    for cut in cuts or [pitch * i for i in range(1, count)]:
        owners += columns >= transparent_seam(alpha, cut, radius)[:, None]
    if effect:
        keep_connected_poses(alpha, owners)
    else:
        assign_connected_ink(alpha, owners)
    poses = []
    for owner in range(count):
        cell = pixels.copy()
        cell[..., 3][owners != owner] = 0
        frame = Image.fromarray(cell)
        bounds = frame.getbbox()
        if bounds is None:
            raise ValueError(f"Empty animation frame {owner + 1}")
        poses.append(frame.crop(bounds))
    return poses


def load_poses(index, bounds, specs):
    pixels = np.array(Image.open(SOURCE / "Fuentes" / f"{index}.png").convert("RGBA"))
    pixels[...,3][pixels[...,3] < 30] = 0
    if index == 12:
        # The magenta dummy is a reference for the throw choreography.
        # The game already draws the opponent from its own animation.
        r,g,b,a = pixels.transpose(2,0,1).astype(np.int16)
        dummy = (r>138)&(b>128)&(b>g+12)&(b>r-32)
        pixels[...,3][dummy] = 0
    if index == 11:
        # Remove the printed pose numbers below each row.
        for top, bottom in ((150,164),(320,337),(486,510),(654,682)):
            pixels[top:bottom,:,3] = 0
        # A few digits straddle the start of the margin. Remove their detached
        # strokes without erasing the feet or purple particles on the same row.
        alpha = pixels[..., 3]
        components, _ = label(alpha >= 30, structure=np.ones((3, 3)))
        for component, (ys, xs) in enumerate(find_objects(components), 1):
            in_margin = any(top <= ys.start < bottom for top, bottom in
                            ((142, 164), (309, 337), (477, 510), (643, 682)))
            if not in_margin or ys.stop - ys.start > 18 or xs.stop - xs.start > 28:
                continue
            ink = components[ys, xs] == component
            rgb = pixels[ys, xs, :3][ink]
            if np.median(rgb.max(axis=1)) < 100 and np.median(np.ptp(rgb, axis=1)) < 24:
                alpha[ys, xs][ink] = 0
    if index == 16:
        # The guide lines run across otherwise transparent space between strips.
        for y in bounds[1:-1]:
            pixels[y-2:y+2,:,3] = 0
    alpha = pixels[..., 3]
    rows = np.zeros(alpha.shape, dtype=np.intp)
    ys = np.arange(alpha.shape[0])[:, None]
    for y in bounds[1:-1]:
        rows += ys >= transparent_seam(alpha.T, y, 13)
    # A star's glow may touch the explosion on the line below.
    if index != 13:
        keep_connected_poses(alpha, rows)
    for row, spec in enumerate(specs):
        name, count, *limits = spec
        low, high = np.flatnonzero(np.any(rows == row, axis=1))[[0, -1]]
        strip = pixels[low:high+1].copy()
        strip[..., 3][rows[low:high+1] != row] = 0
        left, right = limits or (0, strip.shape[1])
        if not limits:
            ink = (strip[...,3] >= 135).sum(axis=0)
            span = np.flatnonzero(ink >= 3)
            if span.size:
                left, right = max(0,span[0]-5), min(strip.shape[1],span[-1]+6)
        try:
            cuts = CUTS.get(name)
            if cuts:
                cuts = [x*2 for x in cuts]
                assert len(cuts)+1==count and left<cuts[0]<cuts[-1]<right
            poses = split_poses(strip[:, left:right], count,
                                [cut - left for cut in cuts] if cuts else None, effect=name in FX)
            if index == 12:
                poses = [pose.crop(pose.getbbox()) for pose in map(keep_body, poses)]
        except ValueError as error:
            raise ValueError((index,name,count,left,right)) from error
        yield name, poses


def build():
    animations, frames, tiles, source_rows = {}, {}, {}, []
    for index, (bounds, specs) in SHEETS.items():
        strips = list(load_poses(index, bounds, specs))
        reference = strips[0][1][:3]
        # Calibrate against comparable poses from each source sheet. A crouching
        # or horizontal silhouette must keep its proportions instead of being
        # stretched to the standing guard height.
        expected = {2: 102, 6: 86, 7: 76, 15: 109, 16: 105}.get(index, COMBAT_GUARD_HEIGHT)
        if index == 13:
            scale = .62
        else:
            scale = expected / median(im.height for im in reference)
        for name, poses in strips:
            source_rows.append((name, len(poses)))
            steps = []
            # The beam sheet draws the body smaller once the blast fills the
            # frame. Correct the entire sequence together, including the beam.
            for i, im in enumerate(poses, 1):
                pose_scale = scale * espia_pose_scale(name)
                w,h = (max(1,round(v*pose_scale)) for v in im.size)
                key = f"{name}-{i}"
                tiles[key] = resize_combat_sprite(im, (w, h), sharpen=name not in FX)
                if name in FX:
                    frame = {"origin":[w//2+1,h//2+1]}
                else:
                    low = name in {"crouch","crouchPunch","crouchKick","sweep","lowSweep","hurtCrouch","blockLow","parryLow"}
                    # Track the warm-colored dress and skin so purple effects
                    # cannot move the character's ground anchor.
                    r,g,b,a = np.array(tiles[key]).transpose(2,0,1).astype(np.int16)
                    body = (a>150)&(r>g+16)&(r>b+22)
                    ys,xs = np.nonzero(body)
                    axis = round(np.median(xs)) if xs.size else w//2
                    foot = min(h-1, int(np.quantile(ys,.997))+3) if ys.size else h-1
                    frame = {"origin":[axis+1,foot+1],"push":[-15,-(56 if low else 80),30,56 if low else 80],
                             "hurt":CROUCHED if low else STANDING}
                    if name in ATTACKS:
                        first,last,box = ATTACKS[name]
                        if first<=i<=last:
                            frame["hit"] = box
                if index in (11, 13):
                    tiles[key] = resize_combat_sprite(im, (2*w, 2*h), sharpen=name not in FX)
                    frame["origin"] = [2*offset - 1 for offset in frame["origin"]]
                    frame["pixelDensity"] = 2
                frames[key] = frame
                ticks = 4 if name in LOOPS else 2
                if name in LOCOMOTION:
                    ticks = 3 if name in LOOPS else 2 - (i % 2)
                if name in QUICK_ATTACKS and "hit" not in frame and i < len(poses):
                    ticks = 2 - (i % 2)
                steps.append([key, ticks])
            animations[name] = steps

    def chain(name, *parts):
        animations[name] = [step.copy() for part in parts for step in animations[part]]

    chain("dashForward","dashForward","runBrake")
    chain("jumpStart","jumpPrepare","jumpStart")
    chain("jumpLand","jumpLand","jumpRecover")
    chain("grab","grab","grabMiss")
    chain("powerGrab","powerGrab","grabMiss")
    chain("throw","grabHold","throw")
    chain("counter","counter","counterMiss")
    chain("idleRelaxed","intro","idleRelaxed")
    chain("ko","loseBalance","knockBack","fallAir","fallGround","bounce","down","koEnd")
    chain("special1Light","rayStart","rayFire")
    chain("bonusPower1","lightStart","lightRush","lightFinish")
    chain("special1Medium","mediumStart","mediumCharge","mediumFinish")
    chain("special1Heavy","heavyStart","heavyDrop","heavyFinish")
    chain("superArt","superStart","superCharge","superBlast","superFinish")
    for name, parts in {
        "hurtHeadMedium":("hurtHeadLight",), "hurtBodyHeavy":("hurtHeadHeavy","hurtAir"),
        "proj-fly-light":("rayTravel",), "proj-hit-light":("rayImpact","rayFade"),
        "proj-fly-medium":("vortex",), "proj-hit-medium":("vortexFade",),
    }.items():
        if all(part in animations for part in parts):
            chain(name,*parts)

    for attack, effect, start, dx, dy in (
        ("bonusPower1","dashFlash",13,46,-55),("bonusPower1","dashFade",16,46,-55),
        ("special1Light","rayCharge",0,47,-61),("special1Light","rayTrail",9,74,-61),
        ("special1Heavy","groundCrack",25,26,-5),("special1Heavy","groundDebris",24,26,-12),
        ("superArt","rgbCharge",0,19,-53),("superArt","circuits",5,32,-52),
        ("superArt","hexagons",12,18,-88),("superArt","pixels",13,18,-86),
        ("superArt","shockwave",19,28,-78),("superArt","laser",22,69,-74),
        ("superArt","sparks",26,75,-71),("superArt","explosion",27,89,-64),
        ("superArt","expansion",28,77,-20),("superArt","dispersal",33,76,-52),
        ("superArt","dissolve",36,34,-55),
    ):
        for i,(key,_) in enumerate(animations[effect]):
            body = animations[attack][start+i][0]
            layer = f"{key}@{attack}"
            ox,oy = frames[key]["origin"]
            density = frames[key].get("pixelDensity", 1)
            frames[layer] = {"origin":[ox-dx*density,oy-dy*density], "pixelDensity":density}
            tiles[layer] = tiles[key]
            animations.setdefault(f"fx:{body}",[]).append([layer,1])

    chain("fatality","superArt")
    for name, steps in animations.items():
        if name not in LOOPS and not name.startswith(("fx:","proj-")):
            steps.append([steps[-1][0],-1])

    atlas, rectangles = pack_sheet(tiles)
    for key, tile in tiles.items():
        frames[key]["src"] = rectangles[id(tile)]
    assert all(key in frames for steps in animations.values() for key,_ in steps)
    events = {"projectile":{
        "light":{"frame":9,"offset":[48,-62]},
        "medium":{"frame":20,"offset":[45,-62]},
    }}
    atlas.save(ASSETS / "IMAGES" / "EspiaAsiatica.webp", lossless=True)
    (ASSETS/"DATA/espia_asiatica.json").write_text(
        json.dumps({"frames":frames,"animations":animations,"events":events},separators=(",",":")),
        encoding="utf8")
    preview = Image.new("RGB",(160+max(n for _,n in source_rows)*105,len(source_rows)*111),"#252535")
    draw = ImageDraw.Draw(preview)
    for row,(name,count) in enumerate(source_rows):
        draw.text((8,row*111+41),name,fill="white")
        for index in range(1,count+1):
            tile = tiles[f"{name}-{index}"].copy()
            tile.thumbnail((101,103))
            preview.paste(tile,(160+(index-1)*105+(105-tile.width)//2,(row+1)*111-tile.height),tile)
    preview.save(SOURCE/"EspiaAsiatica_Hoja_Completa.png")
    from arrange_combat_atlases import arrange
    arrange("EspiaAsiatica")


def espia_pose_scale(name):
    # The walking drawings stand 106–108 px tall beside the 100 px guard.
    # Keep a constant scale throughout each stride, including its natural bob.
    if name == "walkForwards":
        return 100 / 108
    if name == "walkBackwards":
        return 100 / 106
    if name in ("dashForward", "dashBackward", "jumpPrepare"):
        return .94
    if name == "superBlast":
        return 1.28
    if name in ("jumpStart", "jumpUp", "jumpForwards", "jumpBackwards"):
        return .96
    if name in ("knockBack", "fallAir", "fallGround", "bounce", "thrown", "down", "koEnd"):
        return 1.09
    if name == "getUp":
        return 1.08
    return 1.0


def pack_sheet(tiles):
    """Keep each source sheet in its own block, with effects in the last band."""
    bands = ((1, 0, 2), (4, 14, 15), (16,), (17, 3, 5), (6, 7, 12),
             (8, 9, 10), (11,), (18,), (13,))
    gap = 16
    rectangles, placements = {}, []
    width, top = 0, gap
    for band in bands:
        left, bottom = gap, top
        for source in band:
            row_top = top
            block_right = left
            for name, count, *_ in SHEETS[source][1]:
                row = [tiles[f"{name}-{index}"] for index in range(1, count + 1)]
                row_height = max(sampled_rect_size(tile)[1] for tile in row)
                x = left
                for tile in row:
                    w, h = sampled_rect_size(tile)
                    if x + w + gap > 4096 and x > left:
                        block_right = max(block_right, x)
                        row_top += row_height + gap
                        x = left
                    y = row_top + row_height - h
                    rectangles[id(tile)] = [x, y, w, h]
                    placements.append((tile, (x + 1, y + 1)))
                    x += w + gap
                block_right = max(block_right, x)
                row_top += row_height + gap
            left = block_right + gap
            bottom = max(bottom, row_top)
        width = max(width, left - gap)
        top = bottom + gap
    if width > 4096 or top > 8192:
        raise ValueError(f"Sprite sheet exceeds the texture limit: {width}x{top}")
    atlas = Image.new("RGBA", (width, top))
    for tile, position in placements:
        atlas.alpha_composite(tile, position)
    return atlas, rectangles


if __name__ == "__main__":
    build()
