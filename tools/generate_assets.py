#!/usr/bin/env python3
"""
Генератор моделей, текстур, иконок и превью для мода Ben 10.

Что делает:
  1. Описывает 3D-модели пришельцев (кубоиды) в коде ниже.
  2. Автоматически раскладывает UV и пишет модели в JSON:
        src/main/resources/assets/ben10/alien_models/<alien>.json
  3. Рисует текстуры: основную (<alien>.png) и светящуюся (<alien>_glow.png).
  4. Рисует иконки для HUD, текстуру предмета Омнитрикса, иконку мода.
  5. Рендерит 3D-превью в docs/preview/ (чтобы увидеть модель без запуска игры).

Запуск:  python3 tools/generate_assets.py     (нужны Pillow и numpy)
JSON-модели читает Java-код мода прямо из ресурсов, поэтому после правки
этого скрипта достаточно перезапустить его и пересобрать мод.
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/ben10")
MODEL_DIR = os.path.join(ASSETS, "alien_models")
TEX_DIR = os.path.join(ASSETS, "textures/entity/alien")
GUI_DIR = os.path.join(ASSETS, "textures/gui")
ITEM_DIR = os.path.join(ASSETS, "textures/item")
PREVIEW_DIR = os.path.join(ROOT, "docs/preview")
for d in (MODEL_DIR, TEX_DIR, GUI_DIR, ITEM_DIR, PREVIEW_DIR, os.path.join(GUI_DIR, "alien")):
    os.makedirs(d, exist_ok=True)

# ----------------------------------------------------------------------------
# helpers
# ----------------------------------------------------------------------------
def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, v))

def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))

def mul(c, f):
    return tuple(clamp(c[i] * f) for i in range(3))

def jitter(c, rng, amt):
    n = rng.uniform(-amt, amt)
    return tuple(clamp(c[i] + n) for i in range(3))

def rgb(c):
    return tuple(int(round(clamp(x))) for x in c)

def gradient(stops, t):
    t = clamp(t, 0.0, 1.0)
    for k in range(len(stops) - 1):
        t0, c0 = stops[k]
        t1, c1 = stops[k + 1]
        if t <= t1:
            return lerp(c0, c1, (t - t0) / max(1e-6, (t1 - t0)))
    return stops[-1][1]

FACE_LIGHT = {"top": 1.12, "front": 1.0, "back": 0.82, "right": 0.9, "left": 0.9, "bottom": 0.62}

def face_rects(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }

# ----------------------------------------------------------------------------
# model description helpers
# ----------------------------------------------------------------------------
def box(origin, size, pal, decal=None, inflate=0.0, tag=None):
    return {"origin": list(origin), "size": [int(s) for s in size], "pal": pal,
            "decal": decal, "inflate": inflate, "tag": tag}

def part(name, parent="root", pivot=(0, 0, 0), rot=(0, 0, 0), boxes=()):
    return {"name": name, "parent": parent, "pivot": list(pivot), "rotation": list(rot), "boxes": list(boxes)}

def arm_pair(prefix_r, prefix_l, pr, pl, o_r, o_l, size, pal):
    return [part(prefix_r, "root", pr, boxes=[box(o_r, size, pal)]),
            part(prefix_l, "root", pl, boxes=[box(o_l, size, pal)])]

# ----------------------------------------------------------------------------
# ASCII decals (drawn on the front face). char -> (colour, glow colour or None)
# ----------------------------------------------------------------------------
EMBLEM = [
    "#####",
    ".###.",
    "..#..",
    ".###.",
    "#####",
]
EMBLEM_LEG = {"#": ((90, 255, 110), (90, 255, 110)), "o": ((8, 40, 12), None)}

HEAT_FACE = [
    "........",
    ".bb..bb.",
    ".ee..ee.",
    "........",
    "........",
    ".mmmmmm.",
    "..m..m..",
    "........",
]
HEAT_LEG = {"b": ((14, 12, 14), None), "e": ((255, 250, 190), (255, 245, 170)),
            "m": ((255, 130, 20), (255, 120, 15))}

FOUR_FACE = [
    "........",
    "........",
    ".y.yy.y.",
    ".k.kk.k.",
    "........",
    "..dddd..",
    ".w.dd.w.",
    "........",
]
FOUR_LEG = {"y": ((255, 225, 90), (255, 210, 60)), "k": ((12, 8, 8), None),
            "d": ((70, 10, 12), None), "w": ((245, 240, 225), None)}

XLR8_VISOR = [
    "......",
    "kkkkkk",
    "kccccK",
    "kkkkkk",
    "......",
    "..dd..",
    "......",
]
XLR8_LEG = {"k": ((10, 10, 16), None), "K": ((10, 10, 16), None),
            "c": ((120, 235, 255), (120, 235, 255)), "d": ((10, 40, 90), None)}

DIAMOND_FACE = [
    "........",
    ".bb..bb.",
    ".ee..ee.",
    "........",
    "........",
    "..mmmm..",
    "........",
    "........",
]
DIAMOND_LEG = {"b": ((14, 70, 56), None), "e": ((235, 255, 255), (200, 255, 250)),
               "m": ((20, 100, 76), None)}

STINK_FACE = [
    "......",
    "......",
    "......",
    "......",
    ".dddd.",
    "......",
    "......",
]
STINK_LEG = {"d": ((24, 70, 18), None)}

DECALS = {
    "heat_face": (HEAT_FACE, HEAT_LEG),
    "four_face": (FOUR_FACE, FOUR_LEG),
    "xlr8_visor": (XLR8_VISOR, XLR8_LEG),
    "diamond_face": (DIAMOND_FACE, DIAMOND_LEG),
    "stink_face": (STINK_FACE, STINK_LEG),
}

# ----------------------------------------------------------------------------
# aliens
# ----------------------------------------------------------------------------
def heatblast():
    pal = {
        "rock": dict(kind="rock", base=(46, 42, 44), dark=(22, 20, 22), light=(80, 72, 74), crack=(255, 110, 20), crack_c=(195, 72, 12), cracks=1),
        "rock2": dict(kind="rock", base=(40, 36, 38), dark=(20, 18, 20), light=(70, 62, 64), crack=(255, 125, 25), crack_c=(205, 85, 14), cracks=2),
        "flame": dict(kind="flame"),
    }
    parts = [
        part("body", boxes=[box((-4, 0, -2), (8, 12, 4), "rock", decal="emblem", tag="body")]),
        part("head", boxes=[box((-4, -8, -4), (8, 8, 8), "rock", decal="heat_face", tag="head")]),
        part("flame_c", "head", (0, -8, 0), boxes=[box((-2, -10, -2), (4, 10, 4), "flame")]),
        part("flame_f", "head", (0, -8, -3), (20, 0, 0), boxes=[box((-1.5, -6, -1.5), (3, 6, 3), "flame")]),
        part("flame_b", "head", (0, -8, 3), (-25, 0, 0), boxes=[box((-1.5, -7, -1.5), (3, 7, 3), "flame")]),
        part("flame_l", "head", (3, -8, 0), (0, 0, 22), boxes=[box((-1.5, -7, -1.5), (3, 7, 3), "flame")]),
        part("flame_r", "head", (-3, -8, 0), (0, 0, -22), boxes=[box((-1.5, -7, -1.5), (3, 7, 3), "flame")]),
        part("flame_fl", "head", (2.5, -8, -2.5), (15, 0, 15), boxes=[box((-1, -5, -1), (2, 5, 2), "flame")]),
        part("flame_fr", "head", (-2.5, -8, -2.5), (15, 0, -15), boxes=[box((-1, -5, -1), (2, 5, 2), "flame")]),
        part("right_arm", "root", (-5, 2, 0), boxes=[box((-3, -2, -2), (4, 12, 4), "rock2")]),
        part("left_arm", "root", (5, 2, 0), boxes=[box((-1, -2, -2), (4, 12, 4), "rock2")]),
        part("fist_flame_r", "right_arm", (-1, 10, 0), boxes=[box((-2.5, -6, -2.5), (5, 6, 5), "flame")]),
        part("fist_flame_l", "left_arm", (1, 10, 0), boxes=[box((-2.5, -6, -2.5), (5, 6, 5), "flame")]),
        part("sh_flame_r", "right_arm", (-1, -2, 0), boxes=[box((-1.5, -4, -1.5), (3, 4, 3), "flame")]),
        part("sh_flame_l", "left_arm", (1, -2, 0), boxes=[box((-1.5, -4, -1.5), (3, 4, 3), "flame")]),
        part("right_leg", "root", (-1.9, 12, 0), boxes=[box((-2, 0, -2), (4, 12, 4), "rock2")]),
        part("left_leg", "root", (1.9, 12, 0), boxes=[box((-2, 0, -2), (4, 12, 4), "rock2")]),
        part("boot_flame_r", "right_leg", (0, 12, 0), boxes=[box((-2.5, -4, -2.5), (5, 4, 5), "flame")]),
        part("boot_flame_l", "left_leg", (0, 12, 0), boxes=[box((-2.5, -4, -2.5), (5, 4, 5), "flame")]),
    ]
    return dict(id="heatblast", seed=11, palettes=pal, parts=parts, translucent=False)

def four_arms():
    pal = {
        "skin": dict(kind="skin", base=(198, 52, 40), dark=(138, 30, 28), light=(234, 94, 72), noise=7),
        "skin_d": dict(kind="skin", base=(158, 38, 32), dark=(108, 22, 22), light=(200, 64, 52), noise=6),
        "pants": dict(kind="suit", base=(38, 38, 46), dark=(18, 18, 24), light=(60, 60, 72), noise=4,
                      stripes=[("col", "center", (225, 225, 232))]),
        "belt": dict(kind="suit", base=(22, 22, 26), dark=(10, 10, 14), light=(40, 40, 48), noise=3),
    }
    parts = [
        part("body", boxes=[box((-6, 0, -3), (12, 12, 6), "skin", decal="emblem", tag="body")]),
        part("belt", "body", (0, 0, 0), boxes=[box((-6, 9.5, -3), (12, 2, 6), "belt", inflate=0.4)]),
        part("head", boxes=[box((-4, -8, -4), (8, 8, 8), "skin", decal="four_face", tag="head")]),
        part("brow", "head", (0, 0, 0), boxes=[box((-4, -6, -5), (8, 2, 1), "skin_d")]),
        part("right_arm", "root", (-8.5, 1, 0), boxes=[box((-2.5, -2, -2.5), (5, 13, 5), "skin")]),
        part("left_arm", "root", (8.5, 1, 0), boxes=[box((-2.5, -2, -2.5), (5, 13, 5), "skin")]),
        part("right_arm2", "root", (-11.5, 6, 0), boxes=[box((-2.5, -2, -2), (5, 13, 4), "skin")]),
        part("left_arm2", "root", (11.5, 6, 0), boxes=[box((-2.5, -2, -2), (5, 13, 4), "skin")]),
        part("right_leg", "root", (-3, 12, 0), boxes=[box((-2.5, 0, -2.5), (5, 8, 5), "pants")]),
        part("left_leg", "root", (3, 12, 0), boxes=[box((-2.5, 0, -2.5), (5, 8, 5), "pants")]),
        part("foot_r", "right_leg", (0, 8, 0), boxes=[box((-2.5, 0, -3.5), (5, 4, 6), "skin")]),
        part("foot_l", "left_leg", (0, 8, 0), boxes=[box((-2.5, 0, -3.5), (5, 4, 6), "skin")]),
    ]
    return dict(id="fourarms", seed=23, palettes=pal, parts=parts, translucent=False)

def xlr8():
    pal = {
        "blue": dict(kind="skin", base=(38, 118, 222), dark=(20, 68, 154), light=(100, 180, 255), noise=5),
        "black": dict(kind="suit", base=(24, 24, 34), dark=(12, 12, 20), light=(50, 50, 66), noise=4),
        "body": dict(kind="suit", base=(26, 26, 38), dark=(12, 12, 22), light=(52, 52, 72), noise=4,
                     stripes=[("col", 1, (60, 150, 255)), ("col", -2, (60, 150, 255))], glow_stripes=True),
        "tail": dict(kind="suit", base=(30, 100, 200), dark=(16, 56, 130), light=(90, 170, 250), noise=4,
                     stripes=[("col", "center", (20, 20, 30))]),
    }
    parts = [
        part("body", boxes=[box((-3, 0, -2), (6, 12, 4), "body", decal="emblem", tag="body")]),
        part("head", boxes=[box((-3, -7, -4), (6, 7, 7), "blue", decal="xlr8_visor", tag="head")]),
        part("snout", "head", (0, 0, 0), boxes=[box((-2, -4, -6), (4, 3, 2), "blue")]),
        part("crest_c", "head", (0, -6, 3), (12, 0, 0), boxes=[box((-1, -1, 0), (2, 2, 8), "black")]),
        part("crest_l", "head", (2, -5, 3), (8, 15, 0), boxes=[box((-0.5, -0.5, 0), (1, 1, 6), "black")]),
        part("crest_r", "head", (-2, -5, 3), (8, -15, 0), boxes=[box((-0.5, -0.5, 0), (1, 1, 6), "black")]),
        part("right_arm", "root", (-4.5, 2, 0), boxes=[box((-1.5, -2, -1.5), (3, 9, 3), "blue")]),
        part("left_arm", "root", (4.5, 2, 0), boxes=[box((-1.5, -2, -1.5), (3, 9, 3), "blue")]),
        part("hand_r", "right_arm", (0, 7, 0), boxes=[box((-1.5, 0, -1.5), (3, 3, 3), "black")]),
        part("hand_l", "left_arm", (0, 7, 0), boxes=[box((-1.5, 0, -1.5), (3, 3, 3), "black")]),
        part("right_leg", "root", (-1.5, 12, 0), boxes=[box((-1.5, 0, -1.5), (3, 9, 3), "blue")]),
        part("left_leg", "root", (1.5, 12, 0), boxes=[box((-1.5, 0, -1.5), (3, 9, 3), "blue")]),
        part("foot_r", "right_leg", (0, 9, 0), boxes=[box((-1.5, 0, -4), (3, 3, 6), "black")]),
        part("foot_l", "left_leg", (0, 9, 0), boxes=[box((-1.5, 0, -4), (3, 3, 6), "black")]),
        part("tail1", "body", (0, 10, 2), boxes=[box((-1.5, -1.5, 0), (3, 3, 5), "tail")]),
        part("tail2", "tail1", (0, 0, 5), boxes=[box((-1, -1, 0), (2, 2, 5), "tail")]),
        part("tail3", "tail2", (0, 0, 5), boxes=[box((-0.5, -0.5, 0), (1, 1, 6), "black")]),
    ]
    return dict(id="xlr8", seed=37, palettes=pal, parts=parts, translucent=False)

def diamondhead():
    pal = {
        "crystal": dict(kind="crystal", base=(78, 226, 174), dark=(32, 166, 122), light=(205, 255, 238)),
        "crystal2": dict(kind="crystal", base=(60, 206, 160), dark=(24, 138, 102), light=(172, 250, 226)),
        "suit": dict(kind="suit", base=(22, 26, 26), dark=(10, 12, 12), light=(46, 52, 52), noise=4,
                     stripes=[("col", "center", (236, 240, 240))]),
    }
    parts = [
        part("body", boxes=[box((-5, 0, -3), (10, 12, 6), "suit", decal="emblem", tag="body")]),
        part("chest_crystal", "body", (0, 0, 0), boxes=[box((-4, 7, -4), (8, 4, 1), "crystal")]),
        part("head", boxes=[box((-4, -8, -4), (8, 8, 8), "crystal", decal="diamond_face", tag="head")]),
        part("crown_c", "head", (0, -8, 0), boxes=[box((-1.5, -8, -1.5), (3, 8, 3), "crystal2")]),
        part("crown_l", "head", (2.5, -8, 0), (0, 0, 25), boxes=[box((-1, -6, -1), (2, 6, 2), "crystal2")]),
        part("crown_r", "head", (-2.5, -8, 0), (0, 0, -25), boxes=[box((-1, -6, -1), (2, 6, 2), "crystal2")]),
        part("crown_b", "head", (0, -8, 2), (-22, 0, 0), boxes=[box((-1, -6, -1), (2, 6, 2), "crystal2")]),
        part("crown_f", "head", (0, -8, -2), (22, 0, 0), boxes=[box((-1, -5, -1), (2, 5, 2), "crystal2")]),
        part("right_arm", "root", (-7, 2, 0), boxes=[box((-2, -2, -2), (4, 12, 4), "crystal")]),
        part("left_arm", "root", (7, 2, 0), boxes=[box((-2, -2, -2), (4, 12, 4), "crystal")]),
        part("shoulder_r", "right_arm", (0, -2, 0), (0, 0, -30), boxes=[box((-2, -6, -2), (4, 6, 4), "crystal2")]),
        part("shoulder_l", "left_arm", (0, -2, 0), (0, 0, 30), boxes=[box((-2, -6, -2), (4, 6, 4), "crystal2")]),
        part("spike_r", "right_arm", (0, 6, 2), boxes=[box((-1, -1, 0), (2, 2, 5), "crystal2")]),
        part("spike_l", "left_arm", (0, 6, 2), boxes=[box((-1, -1, 0), (2, 2, 5), "crystal2")]),
        part("right_leg", "root", (-2.5, 12, 0), boxes=[box((-2.5, 0, -2.5), (5, 9, 5), "suit")]),
        part("left_leg", "root", (2.5, 12, 0), boxes=[box((-2.5, 0, -2.5), (5, 9, 5), "suit")]),
        part("foot_r", "right_leg", (0, 9, 0), boxes=[box((-2.5, 0, -3.5), (5, 3, 6), "crystal")]),
        part("foot_l", "left_leg", (0, 9, 0), boxes=[box((-2.5, 0, -3.5), (5, 3, 6), "crystal")]),
    ]
    return dict(id="diamondhead", seed=51, palettes=pal, parts=parts, translucent=False)

def stinkfly():
    pal = {
        "bug": dict(kind="bug", base=(70, 142, 48), dark=(40, 98, 30), light=(150, 210, 96), belly=(196, 228, 136), noise=6),
        "bug_d": dict(kind="bug", base=(52, 112, 38), dark=(28, 76, 22), light=(104, 164, 66), noise=5),
        "eye": dict(kind="eye", base=(255, 156, 24), dark=(196, 96, 10), light=(255, 214, 90)),
        "wing": dict(kind="wing", base=(190, 255, 170), vein=(70, 150, 60)),
        "antenna": dict(kind="plain", base=(40, 96, 30)),
    }
    parts = [
        part("body", boxes=[box((-3, 0, -2), (6, 12, 4), "bug", decal="emblem", tag="body")]),
        part("head", boxes=[box((-3, -7, -3), (6, 7, 6), "bug_d", decal="stink_face", tag="head")]),
        part("snout", "head", (0, 0, 0), boxes=[box((-1.5, -4, -6), (3, 3, 3), "bug")]),
        part("eye_r", "head", (0, 0, 0), boxes=[box((-5, -6.5, -4), (3, 4, 4), "eye")]),
        part("eye_l", "head", (0, 0, 0), boxes=[box((2, -6.5, -4), (3, 4, 4), "eye")]),
        part("antenna_r", "head", (-1.5, -7, -1), (20, 0, -15), boxes=[box((-0.5, -6, -0.5), (1, 6, 1), "antenna")]),
        part("antenna_l", "head", (1.5, -7, -1), (20, 0, 15), boxes=[box((-0.5, -6, -0.5), (1, 6, 1), "antenna")]),
        part("right_arm", "root", (-4.5, 2, 0), boxes=[box((-1.5, -2, -1.5), (3, 12, 3), "bug_d")]),
        part("left_arm", "root", (4.5, 2, 0), boxes=[box((-1.5, -2, -1.5), (3, 12, 3), "bug_d")]),
        part("right_leg", "root", (-1.5, 12, 0), boxes=[box((-1.5, 0, -1.5), (3, 12, 3), "bug_d")]),
        part("left_leg", "root", (1.5, 12, 0), boxes=[box((-1.5, 0, -1.5), (3, 12, 3), "bug_d")]),
        part("wing_r1", "body", (-1.5, 2, 2), boxes=[box((-14, -0.5, 0), (14, 1, 6), "wing")]),
        part("wing_l1", "body", (1.5, 2, 2), boxes=[box((0, -0.5, 0), (14, 1, 6), "wing")]),
        part("wing_r2", "body", (-1.5, 4, 2), boxes=[box((-11, -0.5, 1), (11, 1, 5), "wing")]),
        part("wing_l2", "body", (1.5, 4, 2), boxes=[box((0, -0.5, 1), (11, 1, 5), "wing")]),
    ]
    return dict(id="stinkfly", seed=67, palettes=pal, parts=parts, translucent=True)

ALIENS = [heatblast, four_arms, xlr8, diamondhead, stinkfly]
ACCENT = {"heatblast": (255, 120, 20), "fourarms": (230, 60, 50), "xlr8": (70, 160, 255),
          "diamondhead": (80, 235, 190), "stinkfly": (150, 220, 70)}

# ----------------------------------------------------------------------------
# UV packing
# ----------------------------------------------------------------------------
def pack(model):
    items = []
    for p in model["parts"]:
        for b in p["boxes"]:
            w, h, d = b["size"]
            items.append((b, 2 * d + 2 * w, d + h))
    items.sort(key=lambda it: -it[2])
    for size in (64, 128, 256):
        x = y = rowh = 0
        ok = True
        for b, fw, fh in items:
            if x + fw > size:
                x = 0
                y += rowh
                rowh = 0
            if y + fh > size:
                ok = False
                break
            b["uv"] = [x, y]
            x += fw
            rowh = max(rowh, fh)
        if ok:
            model["texture_size"] = [size, size]
            return
    raise RuntimeError("model does not fit in 256x256: " + model["id"])

# ----------------------------------------------------------------------------
# painting
# ----------------------------------------------------------------------------
def make_cracks(rng, w, h, count):
    cells = set()
    for _ in range(count):
        x, y = rng.randrange(w), rng.randrange(h)
        for _ in range(rng.randint(5, 12)):
            cells.add((x, y))
            dx, dy = rng.choice([(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1)])
            x = clamp(x + dx, 0, w - 1)
            y = clamp(y + dy, 0, h - 1)
    return cells

def pixel(pal, face, i, j, w, h, rng, extra):
    """returns ((r,g,b,a), glow(r,g,b,a) or None)"""
    kind = pal["kind"]
    light = FACE_LIGHT[face]
    t = j / max(1, h - 1)
    glow = None
    a = 255
    if kind == "skin":
        c = lerp(pal["light"], pal["base"], min(1.0, t * 1.5)) if face not in ("top", "bottom") else pal["base"]
        c = jitter(c, rng, pal.get("noise", 6))
    elif kind == "bug":
        c = lerp(pal["light"], pal["base"], min(1.0, t * 1.4)) if face not in ("top", "bottom") else pal["base"]
        if face == "front" and "belly" in pal:
            k = max(0.0, 1.0 - abs(i - (w - 1) / 2.0) / max(1.0, w / 2.0)) * 0.75
            c = lerp(c, pal["belly"], k)
        if rng.random() < 0.05:
            c = mul(c, 0.72)
        c = jitter(c, rng, pal.get("noise", 5))
    elif kind == "suit":
        c = lerp(pal["light"], pal["base"], min(1.0, t * 2.0)) if face not in ("top", "bottom") else pal["base"]
        c = jitter(c, rng, pal.get("noise", 4))
        for st in pal.get("stripes", []):
            kind_s, pos, col = st
            if face in ("top", "bottom"):
                continue
            ci = (w - 1) // 2 if pos == "center" else (pos if pos >= 0 else w + pos)
            if face in ("front", "back", "left", "right") and (i == ci or (pos == "center" and w % 2 == 0 and i == ci + 1)):
                c = col
                if pal.get("glow_stripes"):
                    glow = (col[0], col[1], col[2], 235)
    elif kind == "rock":
        c = lerp(pal["light"], pal["base"], min(1.0, t * 1.3))
        c = jitter(c, rng, 9)
        if rng.random() < 0.12:
            c = mul(c, 0.7)
        if (i, j) in extra.get("cracks", ()):
            c = pal["crack_c"]
            glow = (pal["crack"][0], pal["crack"][1], pal["crack"][2], 255)
        light = max(light, 0.85) if face != "bottom" else light
    elif kind == "flame":
        tt = t if face not in ("top", "bottom") else 0.9
        tt = clamp(tt + rng.uniform(-0.18, 0.18) + 0.08 * math.sin(i * 1.7 + j * 0.9), 0.0, 1.0)
        c = gradient([(0.0, (222, 50, 8)), (0.35, (255, 120, 16)), (0.7, (255, 190, 50)), (1.0, (255, 245, 160))], tt)
        glow = (int(c[0]), int(c[1]), int(c[2]), 255)
        light = 1.0
    elif kind == "crystal":
        f = (i + j * 2 + (3 if face in ("left", "back") else 0)) // 3 % 3
        c = [pal["light"], pal["base"], pal["dark"]][f]
        c = lerp(c, pal["base"], 0.25)
        c = jitter(c, rng, 5)
        if (i + 2 * j) % 13 == 0:
            c = lerp(c, (255, 255, 255), 0.55)
            glow = (200, 255, 245, 150)
    elif kind == "eye":
        f = ((i // 2) + (j // 2)) % 2
        c = pal["light"] if f == 0 else pal["base"]
        if (i + j) % 5 == 0:
            c = pal["dark"]
        c = jitter(c, rng, 6)
        glow = (int(c[0]), int(c[1]), int(c[2]), 170)
    elif kind == "wing":
        if face in ("top", "bottom"):
            vein = (i % 5 == 0) or (j % 3 == 0) or (i + j) % 7 == 0
            if vein:
                c = jitter(pal["vein"], rng, 8)
                a = 235
            else:
                c = jitter(pal["base"], rng, 6)
                a = 105
        else:
            c = pal["vein"]
            a = 235
        light = 1.0
    else:  # plain
        c = jitter(pal["base"], rng, 5)
    c = mul(c, light)
    # edge darkening for definition
    if w > 3 and h > 3 and kind not in ("flame", "wing") and (i == 0 or j == 0 or i == w - 1 or j == h - 1):
        c = mul(c, 0.9)
    return rgb(c) + (a,), glow

def paint_decal(tex, glowt, x0, y0, fw, fh, art, legend):
    ox = (fw - len(art[0])) // 2
    oy = 0
    for j, row in enumerate(art):
        for i, ch in enumerate(row):
            if ch in legend:
                col, g = legend[ch]
                px, py = x0 + ox + i, y0 + oy + j
                if 0 <= ox + i < fw and 0 <= oy + j < fh:
                    tex.putpixel((px, py), rgb(col) + (255,))
                    if g is not None:
                        glowt.putpixel((px, py), rgb(g) + (255,))
                    else:
                        glowt.putpixel((px, py), (0, 0, 0, 0))

def paint_emblem(tex, glowt, x0, y0, fw, fh):
    ox = x0 + (fw - 5) // 2
    oy = y0 + 2
    for j, row in enumerate(EMBLEM):
        for i, ch in enumerate(row):
            if ch == "#":
                # outline
                for dx in (-1, 0, 1):
                    for dy in (-1, 0, 1):
                        px, py = ox + i + dx, oy + j + dy
                        if 0 <= px - x0 < fw and 0 <= py - y0 < fh and tex.getpixel((px, py))[:3] != (90, 255, 110):
                            tex.putpixel((px, py), (6, 30, 10, 255))
                            glowt.putpixel((px, py), (0, 0, 0, 0))
    for j, row in enumerate(EMBLEM):
        for i, ch in enumerate(row):
            if ch == "#":
                px, py = ox + i, oy + j
                if 0 <= px - x0 < fw and 0 <= py - y0 < fh:
                    tex.putpixel((px, py), (90, 255, 110, 255))
                    glowt.putpixel((px, py), (90, 255, 110, 255))

def paint_model(model):
    W, H = model["texture_size"]
    tex = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    glowt = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rng = random.Random(model["seed"])
    for p in model["parts"]:
        for b in p["boxes"]:
            pal = model["palettes"][b["pal"]]
            u, v = b["uv"]
            w, h, d = b["size"]
            for face, (x0, y0, fw, fh) in face_rects(u, v, w, h, d).items():
                extra = {}
                if pal["kind"] == "rock":
                    extra["cracks"] = make_cracks(rng, fw, fh, pal.get("cracks", 2) if face not in ("top", "bottom") else 1)
                for j in range(fh):
                    for i in range(fw):
                        c, g = pixel(pal, face, i, j, fw, fh, rng, extra)
                        tex.putpixel((x0 + i, y0 + j), c)
                        if g is not None:
                            glowt.putpixel((x0 + i, y0 + j), g)
                if face == "front" and b.get("decal"):
                    if b["decal"] == "emblem":
                        paint_emblem(tex, glowt, x0, y0, fw, fh)
                    else:
                        art, legend = DECALS[b["decal"]]
                        paint_decal(tex, glowt, x0, y0, fw, fh, art, legend)
    return tex, glowt

# ----------------------------------------------------------------------------
# JSON export
# ----------------------------------------------------------------------------
def export_json(model):
    out = {"texture_size": model["texture_size"], "translucent": model["translucent"], "parts": []}
    for p in model["parts"]:
        out["parts"].append({
            "name": p["name"], "parent": p["parent"], "pivot": p["pivot"], "rotation": p["rotation"],
            "boxes": [{"uv": b["uv"], "origin": b["origin"], "size": b["size"], "inflate": b["inflate"]} for b in p["boxes"]],
        })
    with open(os.path.join(MODEL_DIR, model["id"] + ".json"), "w") as f:
        json.dump(out, f, indent=1)

# ----------------------------------------------------------------------------
# software 3D preview (orthographic, z-buffered, nearest-neighbour texturing)
# ----------------------------------------------------------------------------
def rot_matrix(pitch, yaw, roll):
    cx, sx = math.cos(pitch), math.sin(pitch)
    cy, sy = math.cos(yaw), math.sin(yaw)
    cz, sz = math.cos(roll), math.sin(roll)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rx @ ry @ rz   # roll first, then yaw, then pitch (same as JOML rotationZYX)

def part_transforms(model):
    by = {p["name"]: p for p in model["parts"]}
    cache = {"root": (np.eye(3), np.zeros(3))}
    def get(name):
        if name in cache:
            return cache[name]
        p = by[name]
        rp, tp = get(p["parent"])
        rl = rot_matrix(*[math.radians(a) for a in p["rotation"]])
        r = rp @ rl
        t = tp + rp @ np.array(p["pivot"], dtype=float)
        cache[name] = (r, t)
        return cache[name]
    for n in by:
        get(n)
    return cache

def descendants(model, root_name):
    names = {root_name}
    changed = True
    while changed:
        changed = False
        for p in model["parts"]:
            if p["parent"] in names and p["name"] not in names:
                names.add(p["name"])
                changed = True
    return names

def render_view(model, tex, glowt, theta_deg, scale, size, center, only=None):
    W, H = size
    img = np.zeros((H, W, 3), dtype=np.float32)
    # background gradient
    for y in range(H):
        k = y / H
        img[y, :, :] = (34 + 22 * (1 - k), 38 + 26 * (1 - k), 44 + 30 * (1 - k))
    zbuf = np.full((H, W), 1e9, dtype=np.float32)
    th = math.radians(theta_deg)
    vy = np.array([[math.cos(th), 0, math.sin(th)], [0, 1, 0], [-math.sin(th), 0, math.cos(th)]])
    tarr = np.array(tex)
    garr = np.array(glowt)
    transforms = part_transforms(model)
    cx, cy = center
    for p in model["parts"]:
        if only is not None and p["name"] not in only:
            continue
        r, t = transforms[p["name"]]
        for b in p["boxes"]:
            ox, oy, oz = b["origin"]
            w, h, d = b["size"]
            inf = b["inflate"]
            x0, y0, z0 = ox - inf, oy - inf, oz - inf
            x1, y1, z1 = ox + w + inf, oy + h + inf, oz + d + inf
            u, v = b["uv"]
            rects = face_rects(u, v, w, h, d)
            faces = {
                "front": ((x0, y0, z0), (x1 - x0, 0, 0), (0, y1 - y0, 0), (0, 0, -1)),
                "back": ((x1, y0, z1), (-(x1 - x0), 0, 0), (0, y1 - y0, 0), (0, 0, 1)),
                "right": ((x0, y0, z1), (0, 0, -(z1 - z0)), (0, y1 - y0, 0), (-1, 0, 0)),
                "left": ((x1, y0, z0), (0, 0, z1 - z0), (0, y1 - y0, 0), (1, 0, 0)),
                "top": ((x0, y0, z1), (x1 - x0, 0, 0), (0, 0, -(z1 - z0)), (0, -1, 0)),
                "bottom": ((x0, y1, z0), (x1 - x0, 0, 0), (0, 0, z1 - z0), (0, 1, 0)),
            }
            for fname, (p0, sv, tv, nrm) in faces.items():
                n = vy @ (r @ np.array(nrm, dtype=float))
                if n[2] >= -1e-4:
                    continue
                P0 = vy @ (r @ np.array(p0, dtype=float) + t)
                S = vy @ (r @ np.array(sv, dtype=float))
                T = vy @ (r @ np.array(tv, dtype=float))
                a11, a12 = S[0] * scale, T[0] * scale
                a21, a22 = S[1] * scale, T[1] * scale
                det = a11 * a22 - a12 * a21
                if abs(det) < 1e-6:
                    continue
                bx, by_ = cx + P0[0] * scale, cy + P0[1] * scale
                xs_ = [bx, bx + a11, bx + a12, bx + a11 + a12]
                ys_ = [by_, by_ + a21, by_ + a22, by_ + a21 + a22]
                ix0, ix1 = max(0, int(math.floor(min(xs_)))), min(W, int(math.ceil(max(xs_))))
                iy0, iy1 = max(0, int(math.floor(min(ys_)))), min(H, int(math.ceil(max(ys_))))
                if ix1 <= ix0 or iy1 <= iy0:
                    continue
                gy, gx = np.mgrid[iy0:iy1, ix0:ix1]
                dx = gx + 0.5 - bx
                dy = gy + 0.5 - by_
                s = (a22 * dx - a12 * dy) / det
                tt = (-a21 * dx + a11 * dy) / det
                m = (s >= 0) & (s < 1) & (tt >= 0) & (tt < 1)
                if not m.any():
                    continue
                rx, ry, rw, rh = rects[fname]
                tx = np.clip((rx + np.floor(s * rw)).astype(int), 0, tarr.shape[1] - 1)
                ty = np.clip((ry + np.floor(tt * rh)).astype(int), 0, tarr.shape[0] - 1)
                col = tarr[ty, tx].astype(np.float32)
                gl = garr[ty, tx].astype(np.float32)
                depth = P0[2] + s * S[2] + tt * T[2]
                shade = float(np.clip(0.72 + 0.28 * (-n[1]) + 0.06 * (-n[2]), 0.55, 1.08))
                ok = m & (col[..., 3] >= 28) & (depth < zbuf[iy0:iy1, ix0:ix1])
                if not ok.any():
                    continue
                alpha = (col[..., 3] / 255.0)[..., None]
                sub = img[iy0:iy1, ix0:ix1]
                lit = col[..., :3] * shade
                blended = sub * (1 - alpha) + lit * alpha
                add = gl[..., :3] * (gl[..., 3:4] / 255.0)
                blended = np.minimum(255.0, blended + add)
                sub[ok] = blended[ok]
                zsub = zbuf[iy0:iy1, ix0:ix1]
                solid = ok & (col[..., 3] >= 200)
                zsub[solid] = depth[solid]
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGB")

def make_preview(model, tex, glowt):
    S = 7
    size = (300, 380)
    views = []
    for ang in (0, 35, 90, 180):
        views.append(render_view(model, tex, glowt, ang, S, size, (150, 24 * S + 10)))
    sheet = Image.new("RGB", (size[0] * len(views), size[1]))
    for k, vimg in enumerate(views):
        sheet.paste(vimg, (k * size[0], 0))
    sheet.save(os.path.join(PREVIEW_DIR, model["id"] + ".png"))

# ----------------------------------------------------------------------------
# icons / hud / item textures
# ----------------------------------------------------------------------------
def supersample_draw(size, fn, ss=4):
    im = Image.new("RGBA", (size * ss, size * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    fn(d, ss)
    return im.resize((size, size), Image.LANCZOS)

def hourglass(d, cx, cy, hw, hh, fill):
    d.polygon([(cx - hw, cy - hh), (cx + hw, cy - hh), (cx, cy), (cx + hw, cy + hh), (cx - hw, cy + hh), (cx, cy)], fill=fill)

def draw_omnitrix_face(size, with_band=True):
    def fn(d, ss):
        s = size * ss
        c = s / 2
        if with_band:
            band_h = s * 0.34
            d.rounded_rectangle([0, c - band_h / 2, s, c + band_h / 2], radius=s * 0.04, fill=(48, 50, 56, 255))
            d.rectangle([0, c - band_h / 2, s, c - band_h / 2 + s * 0.03], fill=(86, 90, 98, 255))
            d.rectangle([0, c + band_h / 2 - s * 0.03, s, c + band_h / 2], fill=(26, 28, 32, 255))
        r = s * 0.40
        d.ellipse([c - r - s * 0.03, c - r - s * 0.03, c + r + s * 0.03, c + r + s * 0.03], fill=(22, 24, 28, 255))
        d.ellipse([c - r, c - r, c + r, c + r], fill=(150, 156, 164, 255))
        r2 = r * 0.88
        d.ellipse([c - r2, c - r2, c + r2, c + r2], fill=(34, 36, 40, 255))
        r3 = r * 0.78
        steps = 14
        for k in range(steps):
            t = k / (steps - 1)
            rr = r3 * (1 - t)
            col = (int(20 + 90 * t), int(150 + 105 * t), int(40 + 80 * t), 255)
            d.ellipse([c - rr, c - rr, c + rr, c + rr], fill=col)
        hourglass(d, c, c, r * 0.36, r * 0.52, (12, 16, 12, 255))
    return supersample_draw(size, fn)

def make_item_and_gui():
    item = draw_omnitrix_face(32, True)
    item.save(os.path.join(ITEM_DIR, "omnitrix.png"))
    # icon of the mod
    icon = Image.new("RGBA", (128, 128), (14, 22, 16, 255))
    px = icon.load()
    for y in range(128):
        for x in range(128):
            dd = math.hypot(x - 64, y - 64) / 90.0
            k = max(0.0, 1.0 - dd)
            px[x, y] = (int(10 + 20 * k), int(20 + 70 * k), int(14 + 30 * k), 255)
    face = draw_omnitrix_face(128, True).resize((112, 112), Image.LANCZOS)
    icon.alpha_composite(face, (8, 8))
    icon.save(os.path.join(ASSETS, "icon.png"))

    def dial(d, ss):
        s = 64 * ss
        c = s / 2
        for rad, col in ((31.5, (18, 22, 18, 255)), (30, (54, 60, 54, 255)), (28.5, (22, 26, 22, 255))):
            r = rad * ss
            d.ellipse([c - r, c - r, c + r, c + r], fill=col)
        r = 26.5 * ss
        d.ellipse([c - r, c - r, c + r, c + r], fill=(60, 255, 100, 255))
        r = 23.5 * ss
        d.ellipse([c - r, c - r, c + r, c + r], fill=(0, 0, 0, 0))
        # notches
        for k in range(12):
            a = k * math.pi / 6
            x0, y0 = c + math.cos(a) * 29 * ss, c + math.sin(a) * 29 * ss
            x1, y1 = c + math.cos(a) * 31 * ss, c + math.sin(a) * 31 * ss
            d.line([x0, y0, x1, y1], fill=(120, 130, 120, 255), width=int(1.2 * ss))
    dial_img = supersample_draw(64, dial, ss=6)
    # erase inner disc properly (supersample drew transparent over, make sure it's cleared)
    arr = np.array(dial_img)
    yy, xx = np.mgrid[0:64, 0:64]
    inner = (np.hypot(xx - 31.5, yy - 31.5) < 23.5)
    arr[inner] = (0, 0, 0, 0)
    Image.fromarray(arr, "RGBA").save(os.path.join(GUI_DIR, "omnitrix_dial.png"))

def make_icon(model, tex, glowt, accent):
    head_names = descendants(model, "head")
    S = 11
    view = render_view(model, tex, glowt, 28, S, (180, 180), (90, 90 + 4 * S), only=head_names)
    view = view.convert("RGBA")
    # keep only pixels that aren't background: re-render with transparent bg mask
    bg = render_view(model, Image.new("RGBA", tex.size, (0, 0, 0, 0)), Image.new("RGBA", tex.size, (0, 0, 0, 0)), 28, S, (180, 180), (90, 90 + 4 * S), only=head_names)
    va, ba = np.array(view).astype(int), np.array(bg.convert("RGBA")).astype(int)
    mask = (np.abs(va[..., :3] - ba[..., :3]).sum(axis=2) > 6)
    out = np.zeros((180, 180, 4), dtype=np.uint8)
    out[..., :3] = va[..., :3]
    out[..., 3] = np.where(mask, 255, 0)
    head = Image.fromarray(out, "RGBA").resize((92, 92), Image.LANCZOS)
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(icon)
    d.ellipse([1, 1, 62, 62], fill=(16, 24, 18, 235), outline=accent + (255,), width=2)
    icon.alpha_composite(head.resize((56, 56), Image.LANCZOS), (4, 4))
    # ring on top
    d2 = ImageDraw.Draw(icon)
    d2.ellipse([1, 1, 62, 62], outline=accent + (255,), width=2)
    icon.save(os.path.join(GUI_DIR, "alien", model["id"] + ".png"))

# ----------------------------------------------------------------------------
def main():
    make_item_and_gui()
    for fn in ALIENS:
        model = fn()
        pack(model)
        tex, glowt = paint_model(model)
        tex.save(os.path.join(TEX_DIR, model["id"] + ".png"))
        glowt.save(os.path.join(TEX_DIR, model["id"] + "_glow.png"))
        export_json(model)
        make_preview(model, tex, glowt)
        make_icon(model, tex, glowt, ACCENT[model["id"]])
        print("ok", model["id"], model["texture_size"])

if __name__ == "__main__":
    main()
