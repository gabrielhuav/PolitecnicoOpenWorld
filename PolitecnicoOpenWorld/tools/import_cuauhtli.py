"""Build Cuauhtli from the fourteen original warrior sheets, in reading order."""
import json
from statistics import median

import numpy as np
from PIL import Image
from scipy.ndimage import find_objects, label, binary_propagation

from import_titan_bienestar import ASSETS, PROJECT, complete_body_row, resize_combat_sprite, sampled_rect_size, split_row

SOURCE = PROJECT.parent / "newSFAssets/Cuauhtli"
# Each row has an independent extent. Short rows end after the last real drawing.
SHEETS = [
    ("idle walkForwards walkBackwards run dashForward dashBackward crouchDown crouch crouchUp idleTurn crouchTurn", [8]*11, [0,155,290,425,560,686,817,955,1060,1190,1333,1470]),
    ("jumpStart launch jumpUp jumpForwards jumpBackwards jumpLand", [8]*6, [0,192,369,552,730,918,1086]),
    ("lightPunch mediumPunch heavyPunch overhead", [9,11,12,12], [0,179,357,534,717]),
    ("blockHigh blockLow parryHigh parryLow", [10]*4, [0,196,392,590,793]),
    ("lightKick mediumKick heavyKick longKick", [10,12,14,14], [0,188,368,540,724]),
    ("crouchPunch crouchKick crouchHeavyPunch sweep airPunch airKick", [10,11,13,13,11,13], [0,121,240,360,475,589,724]),
    ("special1Light spearFlash", [18,8], [0,450,724]),
    ("special1Medium shieldFlash", [18,8], [0,450,724]),
    ("bonusPower1", [8]*5, [0,220,420,610,795,992]),
    ("goldenEagle", [8]*5, [0,203,398,594,794,992]),
    ("victory", [8]*5, [0,201,400,598,796,992]),
    ("taunt", [8]*5, [0,208,414,616,813,992]),
    ("special1Heavy windCharge windTravel windImpact windFade", [17,6,6,6,6], [0,228,362,461,600,724]),
    ("sacredFlight blueEagle windArc diveTrail landingFlash shockwave explosion feathers", [24,5,5,5,6,6,6,6], [0,153,247,340,425,507,561,643,724]),
]
FX = set("spearFlash shieldFlash windCharge windTravel windImpact windFade blueEagle windArc diveTrail landingFlash shockwave explosion feathers".split())
MOVEMENT_TICKS = {"idle": 4, "walkForwards": 4, "walkBackwards": 4}
LOOPS = set("idle walkForwards walkBackwards run crouch jumpUp jumpForwards jumpBackwards airPunch airKick stun idleRelaxed".split())


def open_sheet(index):
    pixels = np.array(Image.open(SOURCE / f"{index:02}.png").convert("RGBA"))
    alpha = pixels[..., 3]
    if index == 6:
        # Remove only neutral white connected to the background. Keep loincloth
        # highlights and the pale yellow spear flash in the second row.
        rgb = pixels[..., :3]
        neutral = (rgb.min(2) > 218) & (np.ptp(rgb, axis=2) < 18)
        seed = np.zeros_like(neutral)
        seed[[0,-1],:] = neutral[[0,-1],:]
        seed[:,[0,-1]] = neutral[:,[0,-1]]
        alpha[binary_propagation(seed, mask=neutral)] = 0
    alpha[alpha < 10] = 0
    return Image.fromarray(pixels)


def cut_strip(sheet, top, bottom, name, count, plain_body=False):
    if plain_body:
        poses = complete_body_row(sheet, 0, top, sheet.width, bottom, count)
        if poses is not None:
            return poses
    band = sheet.crop((0, top, sheet.width, bottom))
    a = np.asarray(band.getchannel("A"))
    columns = np.flatnonzero((a > 65).sum(0) >= 2)
    left, right = max(0,int(columns[0])-5), min(sheet.width,int(columns[-1])+6)
    labels, _ = label(a > 100)
    bodies = []
    for component, bounds in enumerate(find_objects(labels), 1):
        if (labels[bounds] == component).sum() > 1400:
            xs = bounds[1]
            bodies.append((xs.start + xs.stop) / 2)
    centers = sorted(bodies) if len(bodies) == count and name not in FX else None
    # The forward shield of pose 10 sits above the back sandal of pose 11.
    guides = {10: [(225, 1204), (300, 1238), (340, 1216), (354, 1204),
                   (365, 1185), (385, 1175), (407, 1172)]} if name == "special1Medium" else None
    return split_row(sheet, top, bottom, count, left, right, centers=centers, guides=guides)


def add_defeat_sheet(path, tiles, frames, animations):
    with Image.open(path) as source:
        sheet = source.convert("RGBA")
    occupied = (np.asarray(sheet.getchannel("A")) > 64).sum(axis=1) >= 3
    starts = np.flatnonzero(occupied & ~np.r_[False, occupied[:-1]])
    ends = np.flatnonzero(occupied & ~np.r_[occupied[1:], False]) + 1
    bands = []
    for start, end in zip(starts, ends):
        if bands and start - bands[-1][1] < 10:
            bands[-1][1] = end
        else:
            bands.append([start, end])
    bands = [(a, b) for a, b in bands if b-a > 15]
    if len(bands) != 9:
        raise ValueError(f"Expected nine rows of four defeat poses in {path}, found {len(bands)} rows")
    cuts = [0, *[(end+start)//2 for (_, end), (start, _) in zip(bands, bands[1:])], sheet.height]
    poses = [pose for top, bottom in zip(cuts, cuts[1:])
             for pose in split_row(sheet, top, bottom, 4)]
    # Nearly transparent marks extend far below several sandals. Use the
    # visible silhouette for the ground anchor and retain its soft edge.
    for index, pose in enumerate(poses):
        left, top, right, bottom = pose.getchannel("A").point(lambda a: 255 if a > 64 else 0).getbbox()
        poses[index] = pose.crop((left-2, top-2, right+2, bottom+2))
    # Use the opening guard throughout the fall, even when the body lies flat.
    scale = tiles["idle-1"].height / median(p.height for p in poses[:4])
    steps = []
    for i, pose in enumerate(poses, 1):
        size = tuple(max(1, round(v*scale)) for v in pose.size)
        key = f"defeat-{i}"
        tiles[key] = resize_combat_sprite(pose, size, sharpen=True)
        frames[key] = {"origin": [1+size[0]//2, 1+size[1]], "pixelDensity": 1}
        steps.append([key, 2])
    animations["ko"] = steps


def build():
    from import_militar_futurista import ATTACKS
    template = json.loads((ASSETS / "DATA/militar_futurista.json").read_text())
    frames, tiles, animations = {}, {}, {}
    for index,(names,counts,bounds) in enumerate(SHEETS):
        sheet = open_sheet(index)
        names = names.split()
        rows = [cut_strip(sheet,top,bottom,names[min(i,len(names)-1)],count, plain_body=index < 6)
                for i,(top,bottom,count) in enumerate(zip(bounds,bounds[1:],counts))]
        sheet_scale = (75 if index == 5 else 100) / median(p.height for p in rows[0][:2])
        for row, poses in enumerate(rows):
            name = names[min(row,len(names)-1)]
            scale = (100 / median(p.height for p in poses)
                     if name in ("walkForwards","walkBackwards") else sheet_scale)
            effect = name in FX
            track = animations.setdefault(name, [])
            for pose in poses:
                i = len(track)+1
                key = f"{name}-{i}"
                w,h = [max(1,round(v*scale)) for v in pose.size]
                density = 2 if index in (8,9,13) else 1
                tile = resize_combat_sprite(pose,(w*density,h*density),sharpen=not effect)
                tiles[key] = tile
                origin = [w//2, h//2 if effect else h]
                if not effect:
                    feet = np.asarray(pose.getchannel("A"))[int(pose.height*.84):]
                    xs = np.nonzero(feet>110)[1]
                    if xs.size:
                        origin[0] = round(float(np.median(xs))*scale)
                frame = {"origin":[1+v*density for v in origin],"pixelDensity":density}
                if not effect:
                    low = name.startswith("crouch") or name in ("sweep","parryLow","blockLow")
                    base = template["frames"]["crouch-1" if low else "idle-1"]
                    frame.update(push=base["push"],hurt=base["hurt"])
                if name == "special1Light" and 5 <= i <= 14:
                    frame["hit"] = [12,-66,82,22]
                if name == "special1Medium" and 9 <= i <= 13:
                    frame["hit"] = [10,-76,56,47]
                if name in ATTACKS:
                    start,end,box = ATTACKS[name]
                    if start <= i <= end:
                        frame["hit"] = box
                if name in ("bonusPower1","goldenEagle","sacredFlight") and (21<=i<=32 if name!="sacredFlight" else 7<=i<=17):
                    frame["hit"] = [14,-88,100,67]
                frames[key] = frame
                track.append([key, 1 if name in ("jumpStart","lightPunch","lightKick","bonusPower1","goldenEagle") else 2])

    def layer(body, effect, first, x, y):
        for i,(key,_) in enumerate(animations[effect]):
            body_key = animations[body][first+i-1][0]
            alias = f"{body_key}@{key}"
            tile = tiles[key]
            tiles[alias] = tile
            f = frames[key].copy()
            den = f["pixelDensity"]
            ox,oy = f["origin"]
            f["origin"] = [ox-den*x, oy-den*y]
            frames[alias] = f
            animations.setdefault("fx:"+body_key,[]).append([alias,1])

    layer("special1Light","spearFlash",5,59,-57)
    layer("special1Medium","shieldFlash",6,38,-55)
    layer("special1Heavy","windCharge",4,28,-65)
    for fx,start,x,y in (("blueEagle",5,38,-70),("windArc",8,45,-68),("diveTrail",11,42,-48),
                          ("landingFlash",14,38,-10),("shockwave",16,43,-6),("explosion",18,52,-16),("feathers",19,58,-29)):
        layer("sacredFlight",fx,start,x,y)
    animations["superArt"] = animations["sacredFlight"] + animations["goldenEagle"]
    animations["fatality"] = animations["goldenEagle"].copy()
    animations["jumpUp"] = animations["launch"] + animations["jumpUp"]
    animations["proj-fly-heavy"] = animations["windTravel"].copy()
    animations["proj-hit-heavy"] = animations["windImpact"] + animations["windFade"]
    # Adapt existing guard drawings for reactions absent from the supplied art.
    for name,angles,base in [("recoil",[8,14,8,0],"idle-1"),("lowRecoil",[6,12,5,0],"crouch-1"),
                             ("fall",[15,35,60,83,90],"idle-1")]:
        animations[name] = []
        for i,angle in enumerate(angles):
            key = f"{name}-{i}"
            tile = tiles[base].rotate(angle,Image.Resampling.BICUBIC,expand=True)
            tile = tile.crop(tile.getbbox())
            tiles[key] = tile
            frames[key] = {**frames[base],"origin":[1+tile.width//2,tile.height+1]}
            animations[name].append([key,2])
    for target,source in {"ko":"fall","thrown":"fall","hurtCrouch":"lowRecoil","stun":"recoil",
            "idleRelaxed":"idle","talk":"taunt","grab":"parryHigh","powerGrab":"blockHigh",
            "throw":"overhead","powerThrow":"heavyPunch","counter":"parryHigh"}.items():
        animations[target] = animations[source].copy()
    for target in ("grab","powerGrab","counter"):
        steps = []
        for i,(pose,ticks) in enumerate(animations[target],1):
            alias = f"{target}@{pose}"
            frames[alias] = frames[pose].copy()
            tiles[alias] = tiles[pose]
            if 4 <= i <= 7:
                frames[alias]["hit"] = [8,-72,46,48]
            steps.append([alias,ticks])
        animations[target] = steps
    for area in ("Head","Body"):
        for strength in ("Light","Medium","Heavy"):
            animations["hurt"+area+strength] = animations["recoil"].copy()
    animations["getUp"] = animations["fall"][::-1]+animations["crouchUp"]
    defeat = SOURCE / "defeat.png"
    if defeat.is_file():
        add_defeat_sheet(defeat, tiles, frames, animations)
    for name,steps in animations.items():
        if name not in LOOPS and not name.startswith(("fx:","proj-")):
            steps.append([steps[-1][0],-1])

    # Reserve whole rows per move. All standalone effects follow the body rows.
    placements = {}
    x = y = 8
    tallest = 0
    width = 3072
    ordered = sorted(tiles,key=lambda k: k.rsplit("-",1)[0] in FX)
    previous = None
    spans = {}
    for key in ordered:
        if "@" not in key:
            move = key.rsplit("-",1)[0]
            spans[move] = spans.get(move,0) + sampled_rect_size(tiles[key])[0] + 8
    for key in ordered:
        tile = tiles[key]
        if "@" in key or id(tile) in placements:
            continue
        w,h = sampled_rect_size(tile)
        move = key.rsplit("-",1)[0]
        if x>8 and (x+w+8>width or (move!=previous and (x+spans[move]>width or move in FX and previous not in FX))):
            x,y,tallest=8,y+tallest+8,0
        placements[id(tile)]=[x,y,w,h]
        x+=w+8
        tallest=max(h,tallest)
        previous=move
    atlas=Image.new("RGBA",(width,y+tallest+8))
    assert atlas.height <= 8192
    for key,tile in tiles.items():
        rect=placements[id(tile)]
        frames[key]["src"]=rect
        if "@" not in key:
            atlas.paste(tile,(rect[0]+1,rect[1]+1))
    atlas.save(ASSETS/"IMAGES/Cuauhtli.webp",lossless=True,method=4)
    # Tiempos del ciclo de idle/caminar (ticks de 1/60 s). Con 2 ticks el ciclo duraba 266 ms y se
    # veia tembloroso, sobre todo en gama baja (logica a 30 Hz). 4 ticks ~ el ritmo de La Presidenta.
    for name,ticks in MOVEMENT_TICKS.items():
        animations[name]=[[key,ticks if delay>0 else delay] for key,delay in animations[name]]
    data={"frames":frames,"animations":animations,"events":{"projectile":{"heavy":{"frame":9,"offset":[38,-61]}}}}
    (ASSETS/"DATA/cuauhtli.json").write_text(json.dumps(data,separators=(",",":")),encoding="utf8")
    from arrange_combat_atlases import arrange
    arrange("Cuauhtli")


if __name__ == "__main__":
    build()
