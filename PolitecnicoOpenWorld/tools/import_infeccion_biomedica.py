"""Build the Infección Biomédica atlas from the fifteen original sheets."""
import json
import re
from statistics import median

import numpy as np
from PIL import Image

from import_titan_bienestar import ASSETS, PROJECT, split_row

SOURCE = PROJECT.parent / "newSFAssets/InfeccionBiomedica"
SHEETS = {
    "a1": ([0,128,250,374,496,616,735,859,958,1070,1191,1313],
           [5]*3+[6]*8, "idle walkForwards walkBackwards dashForward dashBackward run crouchDown crouch crouchUp idleTurn crouchTurn"),
    "a2": ([0,164,334,496,672,857,1024], [6]*6,
           "jumpPrepare jumpStart jumpUp jumpForwards jumpBackwards jumpLand"),
    "b1": ([0,181,361,530,724], [12]*4, "lightPunch mediumPunch heavyPunch overhead"),
    "b2": ([0,181,361,550,724], [12]*4, "lightKick mediumKick heavyKick longKick"),
    "c1": ([0,119,234,360,472,593,724], [12]*6, "crouchPunch crouchKick crouchHeavyPunch sweep airPunch airKick"),
    "c2": ([0,181,357,545,724], [12]*4, "blockHigh blockLow parryHigh parryLow"),
    "d1": ([0,350,484,724], [20,6,6], "special1Light lightTravel lightImpact"),
    "d2": ([0,290,480,724], [23,6,6], "special1Medium mediumTravel mediumImpact"),
    "d3": ([0,260,492,724], [21,6,6], "special1Heavy heavyTravel heavyImpact"),
    "d4": ([0,126,266,396,489,573,681,809], [12]*3+[6]*4,
           "superStart superRush superFinish superCharge superTravel superSlash superImpact"),
    "d5": ([0,109,215,330,442,549,657,758,887], [14]*8,
           "grab grabMiss throw counter counterMiss powerGrab powerGrabMiss powerThrow"),
    "d6": ([0,192,382,502,605,751,887], [12,12,6,6,6,6],
           "fatalityStart fatalityFinish fatalityCharge fatalityTravel fatalityImpact fatalityFade"),
    "e1": ([0,130,255,379,504,623,753,838,958,1086], [11]*9,
           "hurtHead hurtBody stun hurtCrouch ko thrown down getUp defeat"),
    "e2": ([0,190,366,550,724], [13]*4, "victory taunt idleRelaxed talk"),
    "t1": ([0,724], [13], "transform"),
}
EFFECTS = {
    "lightTravel", "lightImpact", "mediumTravel", "mediumImpact", "heavyTravel", "heavyImpact",
    "superCharge", "superTravel", "superSlash", "superImpact",
    "fatalityCharge", "fatalityTravel", "fatalityImpact", "fatalityFade",
}
SHORT = {("a1", i):1080 for i in range(3)}
SHORT.update({("d4",i):970 for i in range(3,7)})
SHORT.update({("d6",i):885 for i in range(2,6)})
SHORT.update({("d1",1):825, ("d1",2):815})
# Separate particle clusters can contain gaps inside a single drawing.
CUTS = {
    ("d1",0): [0,129,231,334,437,540,641,744,850,960,1070,1188,1308,1421,1525,1632,1740,1846,1949,2054,2172],
    ("d1",2): [0,112,215,340,480,648,815],
    ("d3",0): [0,121,224,323,417,512,609,704,805,905,1004,1118,1231,1334,1431,1526,1629,1730,1830,1940,2047,2172],
    ("t1",0): [0,160,298,437,573,717,858,1007,1167,1348,1528,1722,1925,2172],
    ("d2",1): [0,350,620,955,1310,1650,2172],
    ("d2",2): [0,475,745,1020,1290,1555,2172],
    ("d3",1): [0,355,645,1005,1390,1725,2172],
    ("d3",2): [0,355,655,980,1335,1700,2172],
}
MELEE = {"lightPunch","mediumPunch","heavyPunch","overhead","lightKick","mediumKick","heavyKick",
         "longKick","crouchPunch","crouchKick","crouchHeavyPunch","sweep","airPunch","airKick","grab","powerGrab"}
LOOPS = {"idle","walkForwards","walkBackwards","run","crouch","jumpUp","jumpForwards","jumpBackwards","airPunch","airKick"}


def build():
    frames, tiles, animations = {}, {}, {}
    for sheet, (bounds, counts, names) in SHEETS.items():
        image = Image.open(SOURCE / f"{sheet}.png").convert("RGBA")
        strips = []
        for row, (top,bottom,count,name) in enumerate(zip(bounds,bounds[1:],counts,names.split())):
            strip = image.crop((0,top,image.width,bottom))
            threshold = 6 if name in EFFECTS else 24
            strip.putalpha(strip.getchannel("A").point(lambda value: value if value >= threshold else 0))
            cuts = CUTS.get((sheet,row))
            try:
                if cuts:
                    crops = [strip.crop((left,0,right,strip.height)) for left,right in zip(cuts,cuts[1:])]
                    poses = [crop.crop(crop.getbbox()) for crop in crops]
                else:
                    poses = split_row(strip,0,strip.height,count,x1=SHORT.get((sheet,row)))
                assert len(poses) == count and all(im.getbbox() for im in poses)
            except (ValueError,AssertionError,TypeError) as exc:
                raise ValueError((sheet,row,name)) from exc
            strips.append((name,poses))
        reference = strips[0][1][-4:] if sheet == "t1" else strips[0][1][:3]
        # One scale per source sheet, calibrated from neutral creature poses.
        scale = 58 / median(p.height for p in reference)
        for name, poses in strips:
            animations[name] = []
            for i, pose in enumerate(poses):
                w, h = [max(1,round(n*scale)) for n in pose.size]
                key = f"{name}-{i+1}"
                tiles[key] = pose.resize((w,h),Image.Resampling.LANCZOS)
                if name in EFFECTS:
                    frames[key] = {"origin":[w//2+1,h//2+1]}
                else:
                    alpha = np.asarray(pose.getchannel("A"))
                    ys,xs = np.nonzero(alpha > 96)
                    feet = xs[ys >= np.quantile(ys,0.80)]
                    axis = round(float(np.median(feet))*scale) if feet.size else w//2
                    low = name in ("ko","down","defeat","hurtCrouch","crouch","sweep")
                    height = 38 if low else 54
                    frames[key] = {"origin":[axis+1,h], "push":[-22,-height,44,height],
                                   "hurt":[[9,-height,31,19],[-34,-height,56,height],[-26,-16,53,16]]}
                    if name in MELEE and 4 <= i <= 7:
                        y = -30 if name in ("sweep","crouchKick","crouchPunch") else -57
                        frames[key]["hit"] = [10,y,58,30]
                animations[name].append([key,2 if name in EFFECTS or name in MELEE else 3])
    animations["jumpStart"] = animations["jumpPrepare"]+animations["jumpStart"]
    animations["getUp"] = animations["down"]+animations["getUp"]
    animations["ko"] = animations["ko"]+animations["defeat"]
    for move in ("grab","counter","powerGrab"):
        animations[move] += animations[move+"Miss"]
    for target in ("Head","Body"):
        for strength in ("Light","Medium","Heavy"):
            animations["hurt"+target+strength] = animations["hurt"+target]
    animations["superArt"] = animations["superStart"]+animations["superRush"]+animations["superFinish"]
    animations["fatality"] = animations["fatalityStart"]+animations["fatalityFinish"]
    animations["bonusPower11"] = animations["transform"]
    for attack, cues, start in (
        ("superArt",("superCharge","superTravel","superSlash","superImpact"),8),
        ("fatality",("fatalityCharge","fatalityTravel","fatalityImpact","fatalityFade"),0),
    ):
        index = start
        for layer_index,cue in enumerate(cues):
            for offset,(effect,_) in enumerate(animations[cue]):
                body = animations[attack][index][0]
                ox,oy = frames[effect]["origin"]
                x = 30+min(35,layer_index*12+offset*2)
                layer = effect+"-layer"
                tiles[layer] = tiles[effect]
                frames[layer] = {"origin":[ox-x,oy+37]}
                animations[f"fx:{body}"]=[[layer,1]]
                if cue in ("superImpact","fatalityImpact") and offset < 3:
                    frames[body]["hit"]=[10,-55,75,37]
                index += 1
    events = {"projectile": {}}
    for strength, launch in (("light",8),("medium",9),("heavy",10)):
        animations["proj-fly-"+strength] = animations[strength+"Travel"]
        animations["proj-hit-"+strength] = animations[strength+"Impact"]
        events["projectile"][strength] = {"frame":launch,"offset":[34,-42]}

    model = next((PROJECT/"shared/src/commonMain").rglob("SfModels.kt")).read_text(encoding="utf8")
    states = set(re.findall(r'^\s+[A-Z][A-Z_0-9]+\("([a-z][A-Za-z0-9]+)"',model,re.M))
    for state in (states & animations.keys()) - LOOPS:
        animations[state] = animations[state]+[[animations[state][-1][0],-1]]
    used = {key for state in states & animations.keys() for key,_ in animations[state]}
    used.update(effect for key in list(used) for effect,_ in animations.get(f"fx:{key}",[]))
    used.update(key for name, steps in animations.items() if name.startswith(("proj-fly-","proj-hit-")) for key,_ in steps)
    assert {id(tiles[key]) for key in used} == {id(tile) for tile in tiles.values()}

    width = 2048
    shelves, placements = [], {}
    for key,tile in sorted(tiles.items(),key=lambda row:-row[1].height):
        identity = id(tile)
        if identity not in placements:
            w,h = tile.width+2,tile.height+2
            shelf = next((s for s in shelves if s[2]+w<=width and h<=s[1]),None)
            if shelf is None:
                shelf=[sum(s[1] for s in shelves),h,0]
                shelves.append(shelf)
            placements[identity]=(tile,[shelf[2],shelf[0],w,h])
            shelf[2]+=w
        frames[key]["src"]=placements[identity][1]
    atlas=Image.new("RGBA",(width,sum(s[1] for s in shelves)))
    assert atlas.height <= 2048, atlas.size
    for tile,(x,y,_,_) in placements.values():
        atlas.alpha_composite(tile,(x+1,y+1))
    atlas.save(ASSETS/"IMAGES/InfeccionBiomedica.webp",lossless=True)
    (ASSETS/"DATA/infeccion_biomedica.json").write_text(
        json.dumps({"frames":frames,"animations":animations,"events":events},separators=(",",":")),encoding="utf8")
    print(f"{len(SHEETS)} sheets, {len(placements)} source frames, {atlas.size}")


if __name__ == "__main__":
    build()
