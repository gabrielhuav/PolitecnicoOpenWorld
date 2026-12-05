"""Arrange the four calibrated combat atlases at a common combat scale."""
import argparse
import json
import math
import re
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets/STREETFIGHTER"
FIGHTERS = {
    "Cuauhtli": "cuauhtli", "TitanBienestar": "titan_bienestar",
    "EspiaAsiatica": "espia_asiatica", "MilitarFuturista": "militar_futurista",
}
# Four-pixel placement increments keep the half-resolution Android crops aligned.
PITCH = 4
GAP = 24

PRIORITY = "idle walkForwards walkBackwards run dashForward dashBackward crouchDown crouch crouchUp idleTurn crouchTurn jumpStart jumpUp jumpForwards jumpBackwards jumpLand lightPunch mediumPunch heavyPunch overhead lightKick mediumKick heavyKick longKick crouchPunch crouchKick crouchHeavyPunch sweep airPunch airKick blockHigh blockLow parryHigh parryLow grab throw counter powerGrab powerThrow special1Light special1Medium special1Heavy bonusPower1 superArt fatality victory taunt".split()


def collect(image, frames, animations, name, source_import=True):
    groups = {}
    assigned = set()
    effects = {tuple(frames[key]["src"]) for move, steps in animations.items()
               if move.startswith(("fx:", "proj-fly", "proj-hit")) for key, _ in steps}
    for move in dict.fromkeys([*PRIORITY, *animations, None]):
        steps = animations.get(move, ()) if move else ((key, 1) for key in frames)
        for key, _ in steps:
            f = frames[key]
            rect = tuple(f["src"])
            if rect in assigned:
                continue
            assigned.add(rect)
            x, y, w, h = rect
            tile = image.crop((x, y, x+w, y+h))
            # Detached marks between the original ground-reaction strips.
            if source_import and (name,key)==("TitanBienestar","floor-reaction-9") and h==36:
                tile.paste((0,0,0,0),(0,30,w,h))
            if source_import and (name,key)==("EspiaAsiatica","fallGround-6") and h==112:
                tile.paste((0,0,0,0),(0,0,w,48))
            if source_import and ((name=="TitanBienestar" and key.startswith(("fall-","floor-reaction-"))) or
                    (name=="EspiaAsiatica" and key.startswith("fallGround-"))):
                # A faint horizontal guide can sit far above the fallen body.
                alpha = tile.getchannel("A")
                rows = [bool(alpha.crop((0,i,w,i+1)).getbbox()) for i in range(h)]
                for i in range(1,h//2):
                    if any(rows[:i]) and not any(rows[i:i+12]) and sum(rows[:i])<=5:
                        tile.paste((0,0,0,0),(0,0,w,i))
                        break
            prefix = re.sub(r"-\d+$", "", key)
            groups.setdefault((rect in effects,prefix), []).append((rect,tile,f))
    return sorted(groups.items(),key=lambda item:item[0][0])


# Each of these strips opens with a full standing pose. Calibrate the strip
# once against the 100-pixel guard, including the effects from its source.
STRIP_CALIBRATION = {
    "TitanBienestar": {"special-light": 100/109, "proj-fly": 100/109,
                       "proj-hit": 100/109, "special": 100/108},
    "MilitarFuturista": {"special1Light": 100/114, "lightEffects": 100/114},
    "Cuauhtli": {"sacredFlight": 100/105},
}


# Ground poses calibrated against the guard and neighboring landing/get-up poses.
# Ease into each adjustment so the transition itself does not introduce a pop.
GROUND_POSE_SCALES = {
    "TitanBienestar": {
        "fall": (1, .94, .90, .88, .88, .88, .89, .90, .92),
        "floor-reaction": (.92,) * 8 + (.98,),
        "getup": (.90, .91, .93, .95, .97, .98, 1, 1, 1, 1),
    },
    "EspiaAsiatica": {
        "knockBack": (1, 1, 1, 1.02, 1.04, 1.06),
        "down": (1.09,) * 6,
        "getUp": (1.03, 1.02, 1, 1, 1, 1),
    },
}


# Relative head sizes measured against idle on the packed sheets. A whole
# strip shares a factor so turning the head cannot change the drawing scale.
HEAD_RATIOS = {
    "MilitarFuturista": {
        1.20: "crouchPunch crouchHeavyPunch crouchKick sweep airPunch airKick",
        .95: "crouchEntry crouch crouchExit crouchTurn",
    },
    "Cuauhtli": {
        .80: "crouchPunch crouchHeavyPunch crouchKick sweep airPunch airKick",
        .90: "crouchDown crouch crouchUp crouchTurn lightPunch mediumPunch heavyPunch overhead lightKick mediumKick heavyKick longKick blockLow parryLow lowRecoil",
    },
    "EspiaAsiatica": {
        1.075: "crouchDown crouch crouchUp crouchTurn",
        1.05: "lightPunch mediumPunch heavyPunch overhead crouchHeavyPunch",
    },
    "TitanBienestar": {
        1.23: "crouch-punch crouch-hp crouch-kick sweep",
        1.18: "air-punch air-kick",
        1.10: "med-punch heavy-punch overhead block-low",
        1.05: "light-punch light-kick med-kick heavy-kick",
    },
}


def uniform_tiles(groups, frames, name, version):
    head_ratios = {prefix: ratio for ratio, strips in HEAD_RATIOS[name].items()
                   for prefix in strips.split()}
    ground_scales = {
        tuple(frames[f"{strip}-{index}"]["src"]): factor
        for strip, factors in GROUND_POSE_SCALES.get(name, {}).items()
        for index, factor in enumerate(factors, 1)
    }
    scales = {}
    for (_,prefix),items in groups:
        for index,(rect,tile,frame) in enumerate(items):
            density = frame.get("pixelDensity",1)
            # Apply the strip calibration only on the source import. The final
            # atlas marks its layout version so re-packing it is idempotent.
            scale = ground_scales.get(rect, 1) if version < 2 else 1
            scale /= head_ratios.get(prefix, 1)
            if version == 0:
                scale *= STRIP_CALIBRATION.get(name,{}).get(prefix,1)
                if name != "TitanBienestar":
                    scale /= density
            scales[rect] = scale
            if scale != 1:
                size = tuple(max(1,round(v*scale)) for v in tile.size)
                content = tile.resize(size,Image.Resampling.LANCZOS)
                # Leave an actual transparent texel on every edge after filtering.
                padded = Image.new("RGBA",tuple((v+3)//2*2 for v in size))
                padded.paste(content,(1,1))
                items[index] = (rect,padded,frame)
    for f in frames.values():
        scale = scales[tuple(f["src"])]
        if scale != 1:
            f["origin"] = [round(v*scale)+1 for v in f["origin"]]
        if name != "TitanBienestar":
            f.pop("pixelDensity",None)


def arrange(name, proof_dir=None):
    data_path = ASSETS / "DATA" / (FIGHTERS[name]+".json")
    image_path = ASSETS / "IMAGES" / (name+".webp")
    data = json.loads(data_path.read_text(encoding="utf8"))
    with Image.open(image_path) as image:
        groups = collect(image, data["frames"], data["animations"], name, not data.get("uniformAtlasVersion"))
    version = data.get("uniformAtlasVersion", 0)
    target_version = 3
    if version < target_version:
        uniform_tiles(groups, data["frames"], name, version)
        data["uniformAtlasVersion"] = target_version
    detailed = name == "TitanBienestar" and any(f.get("pixelDensity",1)>1 for f in data["frames"].values())
    width = 4096 if name == "EspiaAsiatica" or detailed else 2560
    gap = 4 if detailed else GAP
    columns = width // PITCH
    positions = {}
    col = y = row_height = 0
    last_effect = False
    for (effect,_), items in groups:
        spans = [math.ceil((tile.width+gap)/PITCH) for _,tile,_ in items]
        available = columns - col
        # Keep short strips together near a row end; let long strips wrap.
        wrap_strip = sum(spans) > available and available < min(sum(spans)/2, columns/5)
        if col and (effect != last_effect or wrap_strip):
            col,y,row_height = 0,y+row_height,0
        last_effect = effect
        for (old,tile,_),span in zip(items,spans):
            if col+span>columns:
                col,y,row_height = 0,y+row_height,0
            height = tile.height+gap
            x = col*PITCH + ((span*PITCH-tile.width)//4)*2
            top = y + ((height-tile.height)//4)*2
            positions[old] = [x,top,tile.width,tile.height]
            col += span
            row_height = max(row_height,height)
    height = y+row_height
    if height>4096 and detailed:
        # Tight shelves keep the HD sheet inside the texture limit. The JSON
        # retains playback order regardless of the physical placement.
        # Tight packing keeps the HD sheet inside the texture limit. The JSON
        # retains playback order regardless of the physical placement.
        offsets = trim_and_share_tiles(groups)
        packed, height = maxrects_pack(
            {old: tile for _, items in groups for old, tile, _ in items if old not in offsets["shared"]},
            width)
        positions.update(packed)
        for old, first in offsets["shared"].items():
            positions[old] = positions[first]
        for f in data["frames"].values():
            dx, dy = offsets["trim"].get(tuple(f["src"]), (0, 0))
            f["origin"] = [f["origin"][0] - dx, f["origin"][1] - dy]
    if height>4096:
        raise ValueError(f"{name}: atlas height {height} exceeds the mobile budget")
    atlas = Image.new("RGBA",(columns*PITCH,height))
    for _,items in groups:
        for old,tile,_ in items:
            atlas.paste(tile,tuple(positions[old][:2]))
    for f in data["frames"].values():
        f["src"] = positions[tuple(f["src"])]
    if proof_dir:
        write_proof(name,groups,proof_dir)
    atlas.save(image_path,lossless=True,method=4,exact=True)
    if name == "TitanBienestar":
        write_titan_half_atlas(atlas, positions.values(), image_path.with_stem(name + "_half"))
    data_path.write_text(json.dumps(data,separators=(",",":")),encoding="utf8")
    print(name,len(positions),atlas.size,flush=True)


def trim_and_share_tiles(groups):
    """Crop transparent margins (keeping one clear texel) and share identical drawings."""
    import hashlib

    trim, shared, seen = {}, {}, {}
    for _, items in groups:
        for index, (old, tile, frame) in enumerate(items):
            box = tile.getchannel("A").getbbox()
            if box:
                left, top = max(0, box[0] - 1) // 2 * 2, max(0, box[1] - 1) // 2 * 2
                right = min(tile.width, (box[2] + 2 + 1) // 2 * 2)
                bottom = min(tile.height, (box[3] + 2 + 1) // 2 * 2)
                if (left, top, right, bottom) != (0, 0, tile.width, tile.height):
                    tile = tile.crop((left, top, right, bottom))
                    trim[old] = (left, top)
                    items[index] = (old, tile, frame)
            digest = hashlib.sha1(tile.tobytes() + repr(tile.size).encode()).hexdigest()
            if digest in seen and trim.get(old, (0, 0)) == trim.get(seen[digest], (0, 0)):
                shared[old] = seen[digest]
            else:
                seen.setdefault(digest, old)
    return {"trim": trim, "shared": shared}


def maxrects_pack(tiles, width, gap=2, height_limit=4096):
    """Try several orderings and keep the lowest MaxRects layout that fits."""
    orderings = (
        lambda size: size[0] + size[1],
        lambda size: size[0] * size[1],
        lambda size: (min(size), max(size)),
        lambda size: (size[1], size[0]),
    )
    best = None
    for key in orderings:
        try:
            placed, height = _maxrects_pass(tiles, width, gap, height_limit, key)
        except ValueError:
            continue
        if best is None or height < best[1]:
            best = (placed, height)
    if best is None:
        raise ValueError(f"atlas height exceeds the mobile budget ({height_limit})")
    return best


def _maxrects_pass(tiles, width, gap, height_limit, key):
    """MaxRects (best short side fit) on an even grid so the half atlas stays aligned."""
    def even(value):
        return (value + 1) // 2 * 2

    free = [(0, 0, width, height_limit)]
    placed = {}
    order = sorted(tiles.items(), key=lambda item: key(item[1].size), reverse=True)
    for old, tile in order:
        w, h = even(tile.width + gap), even(tile.height + gap)
        best = None
        for fx, fy, fw, fh in free:
            if w <= fw and h <= fh:
                score = min(fw - w, fh - h)
                if best is None or score < best[0]:
                    best = (score, fx, fy)
        if best is None:
            raise ValueError(f"atlas height exceeds the mobile budget ({height_limit})")
        _, x, y = best
        placed[old] = [x, y, tile.width, tile.height]
        split = []
        for fx, fy, fw, fh in free:
            if x >= fx + fw or x + w <= fx or y >= fy + fh or y + h <= fy:
                split.append((fx, fy, fw, fh))
                continue
            if x > fx:
                split.append((fx, fy, x - fx, fh))
            if x + w < fx + fw:
                split.append((x + w, fy, fx + fw - x - w, fh))
            if y > fy:
                split.append((fx, fy, fw, y - fy))
            if y + h < fy + fh:
                split.append((fx, y + h, fw, fy + fh - y - h))
        free = [r for i, r in enumerate(split)
                if not any(j != i and o[0] <= r[0] and o[1] <= r[1] and
                           o[0] + o[2] >= r[0] + r[2] and o[1] + o[3] >= r[1] + r[3] and
                           (o != r or j < i)
                           for j, o in enumerate(split))]
    height = max(y + h for x, y, w, h in placed.values()) + gap
    return placed, even(height)


def write_titan_half_atlas(atlas, rectangles, path):
    from import_titan_bienestar import resize_combat_sprite

    # Filter each frame with its own alpha border before encoding. Android
    # can load this directly into the same memory budget as a sampled bitmap.
    half = Image.new("RGBA", (atlas.width // 2, atlas.height // 2))
    for x, y, w, h in rectangles:
        tile = atlas.crop((x, y, x+w, y+h))
        half.paste(resize_combat_sprite(tile, (w//2, h//2)), (x//2, y//2))
    half.save(path, lossless=True, method=4, exact=True)


def write_proof(name,groups,directory):
    # Ten columns as in the reference. Use gameplay density and a common
    # baseline for bodies, with independent centered slots for effect drawings.
    directory.mkdir(parents=True,exist_ok=True)
    rows = [(effect,items[i:i+10]) for (effect,_),items in groups for i in range(0,len(items),10)]
    cell_w,cell_h = 224,200
    proof = Image.new("RGBA",(10*cell_w,len(rows)*cell_h))
    for row,(effect,items) in enumerate(rows):
        for col,(_,tile,f) in enumerate(items):
            density = f.get("pixelDensity",1)
            if density>1:
                tile = tile.resize((round(tile.width/density),round(tile.height/density)),Image.Resampling.LANCZOS)
            x = (cell_w-tile.width)//2
            y = (cell_h-tile.height)//2 if effect else cell_h-18-tile.height
            assert x>=6 and y>=6,(name,tile.size)
            proof.paste(tile,(col*cell_w+x,row*cell_h+y))
    proof.save(directory/(name+".png"))


if __name__=="__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("fighters",nargs="*")
    parser.add_argument("--proof-dir",type=Path)
    args=parser.parse_args()
    for fighter in args.fighters or FIGHTERS:
        arrange(fighter,args.proof_dir)
