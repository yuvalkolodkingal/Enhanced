#!/usr/bin/env python3
"""The mod's icon (Enhanced): Doctor Doom on his throne, leaning forward, hands clasped, with Stormbreaker broken on
the steps before him and a little blood by it.

Built from the mod's own assets only: his skin (textures/entity/asgardian/doctor_doom.png) on the player model (its arms
and legs bent at the elbow and knee), his cape (textures/entity/suit/doctor_doom_cape.png, hung as DoomCape hangs it)
and the Stormbreaker item model with its textures (models/item/stormbreaker.json), drawn by a small software renderer;
the throne's stone, the braziers' fire, the magic in his hands, the storm and the blood are painted here, the glow in
big square pixels and the light flat on each texel, so it sits with the game's look.

Writes src/main/resources/enhanced_logo.png (512), src/main/resources/pack.png (128) and curseforge/icon.png (1024).
Run: python3 tools/doom/gen_icon.py [out_dir]     (needs Pillow, numpy and opencv-python)
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.environ.get("ENHANCED_ROOT") or os.path.join(HERE, "..", "..")
RES = os.path.join(ROOT, "src", "main", "resources")
TEX = os.path.join(RES, "assets", "enhanced", "textures", "entity")

S = 2048  # rendered at twice the largest size, then scaled down


# ---------------------------------------------------------------- the model
def rot_x(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def rot_y(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rot_z(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def box(quads, tex, u, v, w, h, d, lo, grow, rot, pivot, cut, rows=None):
    """A player-model box: lo is its low corner (x right on screen, y up, z toward the viewer), uv as a skin's."""
    r0, r1 = rows or (0, h)  # a limb's half: only these rows of its sides (lo is then that half's low corner)
    x0, y0, z0 = lo[0] - grow, lo[1] - grow, lo[2] - grow
    x1, y1, z1 = lo[0] + w + grow, lo[1] + (r1 - r0) + grow, lo[2] + d + grow
    faces = [
        # corners in the order uv (0,0) (1,0) (1,1) (0,1), and the face's rectangle on the skin
        ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], (u + d, v + d + r0, w, r1 - r0)),  # front
        ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], (u + d + w + d, v + d + r0, w, r1 - r0)),  # back
        ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], (u, v + d + r0, d, r1 - r0)),  # his right
        ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], (u + d + w, v + d + r0, d, r1 - r0)),  # his left
        ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + d, v, w, d)),  # top
        ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + d + w, v, w, d)),  # bottom
    ]
    p = np.array(pivot, dtype=float)
    for corners, (fu, fv, fw, fh) in faces:
        pts = (np.array(corners, dtype=float) - p) @ rot.T + p
        quads.append((pts, np.array([(fu, fv), (fu + fw, fv), (fu + fw, fv + fh), (fu, fv + fh)], dtype=float), tex, cut, 0))


def turn_down_to(d):
    """The rotation that takes a limb hanging straight down to the direction d."""
    d = np.array(d, dtype=float)
    d = d / np.linalg.norm(d)
    a = np.array([0.0, -1.0, 0.0])
    v = np.cross(a, d)
    c = float(a @ d)
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + k + k @ k / (1 + c)


def block(quads, tex, lo, hi):
    """A plain block of the throne or the floor: its texture laid on by the world's pixels and repeated."""
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    faces = [
        ([(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], lambda p: (p[0], -p[1])),
        ([(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)], lambda p: (-p[0], -p[1])),
        ([(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)], lambda p: (p[2], -p[1])),
        ([(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], lambda p: (-p[2], -p[1])),
        ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], lambda p: (p[0], p[2])),
    ]
    for corners, uv in faces:
        quads.append((np.array(corners, dtype=float), np.array([uv(c) for c in corners], dtype=float), tex, 0, 2))


def ground(x, z):
    """How high the stone is under a point before the throne: the dais, its step, the floor."""
    if z < 15 and abs(x) < 23:
        return 0.0
    if z < 21 and abs(x) < 30:
        return -3.0
    return -6.0


def item_model(quads, model, names, tex_of, scale, rot, at):
    """Elements of a block/item model json (no element rotations), about their own middle, turned and put at a place
    (x, z); it is then let down until it rests on the stone, touching it and nowhere in it."""
    mine = []
    els = [e for e in model["elements"] if e.get("name") in names]
    mid = np.mean([np.add(e["from"], e["to"]) / 2 for e in els], axis=0)
    for e in els:
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        faces = {
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        }
        for name, corners in faces.items():
            f = e["faces"].get(name)
            if not f:
                continue
            u0, v0, u1, v1 = f["uv"]
            pts = (np.array(corners, dtype=float) - mid) * scale @ rot.T + np.array([at[0], 0.0, at[1]])
            mine.append((pts, np.array([(u0, v0), (u1, v0), (u1, v1), (u0, v1)], dtype=float), tex_of[f["texture"]], 0, 0))
    lift = -1e9
    for pts, *_ in mine:
        for a in np.linspace(0, 1, 9):
            for b in np.linspace(0, 1, 9):
                p = (pts[0] * (1 - a) + pts[1] * a) * (1 - b) + (pts[3] * (1 - a) + pts[2] * a) * b
                lift = max(lift, ground(p[0], p[2]) - p[1])
    for pts, uv, tex, cut, flags in mine:
        quads.append((pts + np.array([0.0, lift + 0.06, 0.0]), uv, tex, cut, flags))


def scene(skin, cape, stone, blood, storm_tex, model, dark, iron, cloth):
    q = []
    hip = np.array([0.0, 4.0, 0.0])
    lean = rot_x(math.radians(31))

    def on_body(p):  # a point of the standing body (hips at y 12), on the seated, leaning one
        return hip + lean @ (np.array(p, dtype=float) - np.array([0, 12.0, 0]))

    neck = on_body((0, 24, 0))
    head = rot_y(math.radians(-5)) @ rot_x(math.radians(9))
    for layer, grow in ((0, 0.0), (1, 0.27)):
        o = 16 * layer
        box(q, skin, 32 * layer, 0, 8, 8, 8, (neck[0] - 4, neck[1] - 0.6, neck[2] - 4), 0.5 * layer, head, neck, layer)
        box(q, skin, 16, 16 + o, 8, 12, 4, (-4, hip[1], -2), grow, lean, hip, layer)
        for side, (au, av), (lu, lv) in ((-1, (40, 16 + o), (0, 16 + o)), (1, (32 + o, 48), (16 - o, 48))):
            # the arm: down and forward to the elbow, then in to the hands clasped over the knees
            sh = on_body((side * 6, 22, 0))
            upper = turn_down_to((side * 0.28, -0.78, 0.56))
            box(q, skin, au, av, 4, 12, 4, (sh[0] - 2, sh[1] - 4, sh[2] - 2), grow, upper, sh, layer, rows=(0, 6))
            elbow = sh + upper @ np.array([0, -4.0, 0])
            hand = np.array([side * 1.6, 5.4, 11.6])
            fore = turn_down_to(hand - elbow)
            box(q, skin, au, av, 4, 12, 4, (elbow[0] - 2, elbow[1] - 6, elbow[2] - 2), grow * 0.9, fore, elbow, layer, rows=(6, 12))
            # the leg: the thigh along the seat, the shin down to the floor
            splay = rot_y(math.radians(side * 24))
            top = np.array([side * 2.0, hip[1], 0.0])
            box(q, skin, lu, lv, 4, 12, 4, (top[0] - 2, top[1] - 6, -2), grow, splay @ rot_x(math.radians(-90)), top, layer, rows=(0, 6))
            knee = top + splay @ np.array([0, 0, 8.0])
            box(q, skin, lu, lv, 4, 12, 4, (knee[0] - 2, 0, knee[2] - 2), grow * 0.9, splay, (knee[0], 0, knee[2]), layer, rows=(6, 12))
    # the cape, as DoomCape.cloth and DoomCape.draw make it (body pixels: x across, y down from the shoulders, z behind):
    # the outside, seen from both sides, and the near-black lining 0.14 inside it; its floor is the seat he sits on
    nx, ny = 12, 16
    length, top_half, hem_half, back, floor = 23.5, 5.6, 9.0, 2.25, 12.4
    billow = 8.0
    grid = np.zeros((ny + 1, nx + 1, 3))
    for i in range(nx + 1):
        fx = i / nx * 2 - 1
        y, z = -0.4, back
        for j in range(ny + 1):
            v = j / ny
            half = top_half + (hem_half + billow * 0.025 - top_half) * v
            fold = math.sin(fx * 9.0 + v * 1.5) * 0.45 * v
            wrap = max(0.0, 1.0 - v * 3.2) * 4.6 * fx * fx
            grid[j, i] = (fx * half, y, z - wrap + fold)
            if j == ny:
                break
            angle = math.radians(min(165.0, max(0.0, billow * (0.25 + 0.75 * v))))
            step = length / ny
            dy = step * math.cos(angle)
            if billow < 18.0 and y + dy > floor:
                dy = max(0.0, floor - y)
            y += dy
            z += math.sqrt(max(0.0, step * step - dy * dy))
    for j in range(ny):
        for i in range(nx):
            a, b, c, d = grid[j, i], grid[j, i + 1], grid[j + 1, i + 1], grid[j + 1, i]
            n = np.cross(b - a, d - a)
            n = n / max(np.linalg.norm(n), 1e-9)
            u0, u1 = i / nx * 32, (i + 1) / nx * 32
            v0, v1 = j / ny * 48, (j + 1) / ny * 48
            uv = np.array([(u0, v0), (u1, v0), (u1, v1), (u0, v1)])
            for off, du in ((0.0, 0), (-0.14, 32)):
                pts = np.array([on_body((p[0], 24 - p[1], -p[2])) for p in (np.array([a, b, c, d]) + n * off)])
                q.append((pts, uv + np.array([du, 0]), cape, 0, 1))
    # the throne: a tall back stepped up to a point between two pillars, iron-bound arms, a green cushion, a banner
    # of his cloak's green behind his head; and a brazier of green fire on a post at each side
    for tex, lo, hi in (
            (dark, (-9, 0, -5), (9, 2, 5)), (cloth, (-7.5, 2, -4.5), (7.5, 2.7, 4.5)),
            (dark, (-9, 0, -9), (9, 31, -5)), (cloth, (-5, 9, -5), (5, 31, -4.6)),
            (dark, (-7, 31, -9), (7, 35, -5)), (dark, (-5, 35, -9), (5, 39, -5)), (dark, (-3, 39, -9), (3, 43, -5)),
            (dark, (-13, 0, -10), (-9, 37, -4)), (dark, (9, 0, -10), (13, 37, -4)),
            (iron, (-13.5, 22, -10.5), (-8.5, 23.5, -3.5)), (iron, (8.5, 22, -10.5), (13.5, 23.5, -3.5)),
            (iron, (-13.5, 9.5, -10.5), (-8.5, 11, -3.5)), (iron, (8.5, 9.5, -10.5), (13.5, 11, -3.5)),
            (dark, (-14, 0, -4), (-10, 7.5, 6)), (dark, (10, 0, -4), (14, 7.5, 6)),
            (iron, (-14.5, 7.5, -4), (-9.5, 8.8, 7)), (iron, (9.5, 7.5, -4), (14.5, 8.8, 7)),
            (dark, (-14.5, 0, 5), (-9.5, 7.5, 7.5)), (dark, (9.5, 0, 5), (14.5, 7.5, 7.5)),
            (dark, (-19.5, 0, -6), (-16.5, 15, -3)), (dark, (16.5, 0, -6), (19.5, 15, -3)),
            (iron, (-20.5, 15, -7), (-15.5, 17, -2)), (iron, (15.5, 15, -7), (20.5, 17, -2)),
            (stone, (-23, -3, -12), (23, 0, 15)), (stone, (-30, -6, -12), (30, -3, 21)), (stone, (-140, -9, -12), (140, -6, 90))):
        block(q, tex, lo, hi)
    # Stormbreaker, broken: the haft with its hammer thrown against the steps, the blade snapped off it in two shards
    item_model(q, model, ("pommel", "handle", "socket", "hammer", "blade_neck"), storm_tex, 1.05,
               rot_y(math.radians(14)) @ rot_x(math.radians(-62)) @ rot_z(math.radians(72)), (-9.0, 21.0))
    item_model(q, model, ("blade_2", "blade_3", "blade_edge"), storm_tex, 1.05,
               rot_y(math.radians(-16)) @ rot_x(math.radians(-50)) @ rot_z(math.radians(-32)), (12.0, 19.5))
    # a little blood: under the shards on the step, and dripped onto the floor
    for (x0, x1, z0, z1, y) in ((7.0, 18.0, 15.4, 20.9, -2.97), (11.0, 19.0, 21.5, 27.0, -5.97), (2.0, 5.0, 17.5, 20.0, -2.97)):
        pts = np.array([(x0, y, z0), (x1, y, z0), (x1, y, z1), (x0, y, z1)], dtype=float)
        q.append((pts, np.array([(0, 0), (16, 0), (16, 16), (0, 16)], dtype=float), blood, 0, 0))
    # where his eyes are (the skin's face: the eyes' pupils at x 2 and 5 of 8, y 4 of 8 from the top)
    eyes = [neck + head @ np.array([ex, 8 - 0.6 - 4.5, 4.55]) for ex in (-1.5, 1.5)]
    return q, eyes


# ---------------------------------------------------------------- the renderer
def render(quads, textures, view, eye_z, focal, centre, n_px=None, parallel=False):
    """Draws the quads; parallel: as a light far away sees them (focal is then pixels to the body pixel)."""
    S = n_px or globals()["S"]
    col = np.zeros((S, S, 3), np.float32)
    nrm = np.zeros((S, S, 3), np.float32)
    pos = np.zeros((S, S, 3), np.float32)
    zb = np.full((S, S), -1e9, np.float32)
    hit = np.zeros((S, S), bool)
    texel_id = np.zeros((S, S), np.int64)  # which texel of which quad (so the light can be flat on each)
    which = np.zeros((S, S, 3), np.int16)  # the texture, and the texel's place on it

    def project(p):
        c = p @ view.T
        w = np.ones(len(c)) if parallel else eye_z - c[:, 2]
        return np.stack([centre[0] + focal * c[:, 0] / w, centre[1] - focal * c[:, 1] / w], 1), w, c

    for qi, (pts, uv, tex, cut, flags) in enumerate(quads):
        cloth = flags & 1
        scr, w, cam = project(pts)
        n = np.cross(cam[3] - cam[0], cam[1] - cam[0])
        ln = np.linalg.norm(n)
        if ln < 1e-9:
            continue
        n = n / ln
        to_eye = np.array([0.0, 0.0, 1.0]) if parallel else np.array([0, 0, eye_z]) - cam.mean(0)
        facing = float(n @ to_eye) > 0
        if not facing and not cloth:
            continue
        timg = textures[tex]
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = scr[list(tri)]
            x0, x1 = int(max(0, math.floor(min(a[0], b[0], c[0])))), int(min(S - 1, math.ceil(max(a[0], b[0], c[0]))))
            y0, y1 = int(max(0, math.floor(min(a[1], b[1], c[1])))), int(min(S - 1, math.ceil(max(a[1], b[1], c[1]))))
            if x1 < x0 or y1 < y0:
                continue
            den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(den) < 1e-9:
                continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            l0 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / den
            l1 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / den
            l2 = 1 - l0 - l1
            inside = (l0 >= -1e-4) & (l1 >= -1e-4) & (l2 >= -1e-4)
            if not inside.any():
                continue
            iw = [1 / w[t] for t in tri]
            k = l0 * iw[0] + l1 * iw[1] + l2 * iw[2]
            b0, b1, b2 = l0 * iw[0] / k, l1 * iw[1] / k, l2 * iw[2] / k
            uu = b0 * uv[tri[0], 0] + b1 * uv[tri[1], 0] + b2 * uv[tri[2], 0]
            vv = b0 * uv[tri[0], 1] + b1 * uv[tri[1], 1] + b2 * uv[tri[2], 1]
            if flags & 2:  # repeated
                tx = np.floor(uu).astype(int) % timg.shape[1]
                ty = np.floor(vv).astype(int) % timg.shape[0]
            else:
                tx = np.clip(np.floor(uu).astype(int), 0, timg.shape[1] - 1)
                ty = np.clip(np.floor(vv).astype(int), 0, timg.shape[0] - 1)
            texel = timg[ty, tx]
            z = (b0 * cam[tri[0], 2] + b1 * cam[tri[1], 2] + b2 * cam[tri[2], 2]).astype(np.float32)
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            ok = inside & (z > sub) & (texel[..., 3] > 0.5)
            if not ok.any():
                continue
            sub[ok] = z[ok]
            col[y0:y1 + 1, x0:x1 + 1][ok] = texel[..., :3][ok]
            nrm[y0:y1 + 1, x0:x1 + 1][ok] = n if facing else -n
            p3 = b0[..., None] * cam[tri[0]] + b1[..., None] * cam[tri[1]] + b2[..., None] * cam[tri[2]]
            pos[y0:y1 + 1, x0:x1 + 1][ok] = p3[ok]
            hit[y0:y1 + 1, x0:x1 + 1][ok] = True
            fu, fv = np.floor(uu).astype(np.int64), np.floor(vv).astype(np.int64)
            texel_id[y0:y1 + 1, x0:x1 + 1][ok] = ((qi << 22) | ((fv & 2047) << 11) | (fu & 2047))[ok]
            which[y0:y1 + 1, x0:x1 + 1][ok] = np.stack([np.full(tx.shape, tex), tx, ty], -1)[ok]
    return col, nrm, pos, hit, project, zb, texel_id, which


# ---------------------------------------------------------------- the picture
def noise(rnd, size, octaves):
    out = np.zeros((size, size), np.float32)
    amp, total = 1.0, 0.0
    for o in octaves:
        g = rnd.random((o, o)).astype(np.float32)
        img = Image.fromarray((g * 255).astype(np.uint8)).resize((size, size), Image.BICUBIC)
        out += amp * np.asarray(img, np.float32) / 255
        total += amp
        amp *= 0.55
    return out / total


def backdrop(rnd, glow_xy):
    n = 1024
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32) / n
    cloud = noise(rnd, n, (3, 6, 12, 24, 48, 96))
    cloud2 = noise(rnd, n, (4, 9, 20, 44))
    c = np.clip((cloud - 0.40) * 3.2, 0, 1)
    img = np.zeros((n, n, 3), np.float32)
    base = np.array([0.020, 0.035, 0.045])
    lit = np.array([0.13, 0.22, 0.21])
    img += base + (lit - base) * (c ** 1.4)[..., None]
    # the storm's green heart behind him, and a second glow higher up
    d = np.hypot(xx - 0.56, yy - 0.40)
    glow = np.exp(-(d / 0.30) ** 2) * (0.35 + 0.65 * cloud2)
    img += glow[..., None] * np.array([0.05, 0.30, 0.11])
    d2 = np.hypot(xx - glow_xy[0], yy - glow_xy[1])
    img += (np.exp(-(d2 / 0.22) ** 2) * (0.4 + 0.6 * cloud))[..., None] * np.array([0.06, 0.30, 0.10])
    pil = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    # green lightning in the clouds
    bolts = Image.new("L", (n, n), 0)
    dr = ImageDraw.Draw(bolts)
    for sx, sy, ex, ey, wd in ((0.86, 0.00, 0.80, 0.50, 5), (0.97, 0.10, 0.90, 0.42, 3), (0.42, 0.00, 0.47, 0.20, 3)):
        pts = [(sx * n, sy * n)]
        steps = 11
        for k in range(1, steps + 1):
            f = k / steps
            pts.append(((sx + (ex - sx) * f + (rnd.random() - 0.5) * 0.07) * n, (sy + (ey - sy) * f) * n))
            if k in (4, 7) and wd > 3:
                bx, by = pts[-1]
                br = [(bx, by)]
                for m in range(4):
                    bx += (0.02 + rnd.random() * 0.03) * n * (1 if k == 4 else -1)
                    by += (0.03 + rnd.random() * 0.02) * n
                    br.append((bx, by))
                dr.line(br, fill=170, width=2)
        dr.line(pts, fill=255, width=wd)
    b = np.asarray(bolts, np.float32) / 255
    halo = np.asarray(bolts.filter(ImageFilter.GaussianBlur(14)), np.float32) / 255
    out = np.asarray(pil, np.float32) / 255
    out += halo[..., None] * np.array([0.25, 1.0, 0.35]) * 1.3 + b[..., None] * np.array([0.75, 1.0, 0.8]) * 0.9
    # Castle Doom's towers, far off and blocky, under the storm
    sil = Image.new("L", (n, n), 0)
    ds = ImageDraw.Draw(sil)
    u = n // 64

    def tower(x, top, w, crown=True):
        ds.rectangle([x * u, top * u, (x + w) * u - 1, n], fill=255)
        if crown:
            for k in range(0, w, 2):
                ds.rectangle([(x + k) * u, (top - 1) * u, (x + k + 1) * u - 1, top * u], fill=255)

    ds.rectangle([0, 52 * u, n, n], fill=255)
    for x, top, w in ((0, 38, 7), (8, 45, 5), (55, 34, 8), (49, 44, 5), (13, 49, 4)):
        tower(x, top, w)
    for x, top in ((3, 31), (59, 26)):  # the spires
        ds.polygon([(x * u, top * u), ((x - 2) * u, (top + 8) * u), ((x + 3) * u, (top + 8) * u)], fill=255)
    m = np.asarray(sil, np.float32)[..., None] / 255
    stone = np.array([0.012, 0.022, 0.022]) + 0.02 * out
    out = out * (1 - m) + stone * m
    win = np.zeros((n, n), np.float32)
    for x, y in ((2, 42), (4, 47), (57, 38), (60, 43), (58, 48), (10, 49)):
        win[y * u:(y + 1) * u, x * u:(x + 1) * u] = 1
    out += win[..., None] * np.array([0.25, 0.95, 0.35]) * 0.8
    # darker at the edges
    vig = 1 - 0.55 * np.clip(np.hypot(xx - 0.5, yy - 0.5) / 0.72, 0, 1) ** 2
    out *= vig[..., None]
    return np.asarray(Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8)).resize((S, S), Image.BICUBIC), np.float32) / 255


def stone_texture(rnd):
    """Dark castle stone: big dressed blocks, 16 pixels to the course."""
    t = np.zeros((16, 16, 4), np.float32)
    g = 0.115 + 0.05 * rnd.random((16, 16))
    g[7, :] *= 0.55
    g[15, :] *= 0.55
    g[0:7, 5] *= 0.6
    g[8:15, 13] *= 0.6
    t[..., 0], t[..., 1], t[..., 2], t[..., 3] = g * 0.93, g, g * 0.98, 1
    return t


def dark_texture(rnd):
    """The throne's black stone, cut in tall ribs."""
    t = np.zeros((16, 16, 4), np.float32)
    g = 0.075 + 0.035 * rnd.random((16, 16))
    g[:, 0] *= 0.5
    g[:, 8] *= 0.5
    g[:, 1] *= 1.35
    g[:, 9] *= 1.35
    g[15, :] *= 0.6
    t[..., 0], t[..., 1], t[..., 2], t[..., 3] = g * 0.95, g, g * 1.05, 1
    return t


def iron_texture(rnd):
    t = np.zeros((16, 16, 4), np.float32)
    g = 0.30 + 0.08 * rnd.random((16, 16))
    g[::4, :] *= 0.7
    t[..., 0], t[..., 1], t[..., 2], t[..., 3] = g, g * 1.02, g * 1.0, 1
    return t


def blood_texture(rnd):
    t = np.zeros((16, 16, 4), np.float32)
    yy, xx = np.mgrid[0:16, 0:16]
    d = np.hypot((xx - 7.5) / 7.5, (yy - 7.5) / 6.0) + (rnd.random((16, 16)) - 0.5) * 0.55
    on = d < 0.72
    for x, y in ((1, 3), (14, 12), (13, 2), (2, 13), (15, 7)):
        on[y, x] = True
    shade = 0.75 + 0.25 * rnd.random((16, 16))
    t[..., 0], t[..., 1], t[..., 2] = 0.50 * shade, 0.03, 0.05
    t[..., 3] = on
    return t


def main():
    import json
    import cv2
    out_dir = sys.argv[1] if len(sys.argv) > 1 else None
    rnd = np.random.default_rng(329)

    def tex(path):
        return np.asarray(Image.open(path).convert("RGBA"), np.float32) / 255

    item = os.path.join(RES, "assets", "enhanced", "textures", "item")
    with open(os.path.join(RES, "assets", "enhanced", "models", "item", "stormbreaker.json")) as f:
        model = json.load(f)
    cape = tex(os.path.join(TEX, "suit", "doctor_doom_cape.png"))
    textures = [tex(os.path.join(TEX, "asgardian", "doctor_doom.png")), cape, stone_texture(rnd), blood_texture(rnd),
                dark_texture(rnd), iron_texture(rnd), cape[0:48, 0:32].copy()]  # the cushion and banner: his cloak's cloth
    storm_tex = {}
    for key, ref in model["textures"].items():
        storm_tex["#" + key] = len(textures)
        textures.append(tex(os.path.join(item, ref.split("/")[-1] + ".png")))
    # blood along the broken blade's edge
    bl = textures[storm_tex["#blade"]].copy()
    for x, y in ((13, 5), (14, 6), (14, 7), (15, 7), (13, 8), (14, 9), (15, 10), (10, 6), (11, 7)):
        bl[y, x, :3] = (0.45, 0.03, 0.05)
    textures[storm_tex["#blade"]] = bl

    quads, eyes = scene(0, 1, 2, 3, storm_tex, model, 4, 5, 6)
    view = rot_x(math.radians(5)) @ rot_y(math.radians(8))
    eye_z, focal = 140.0, S * 3.1
    look = np.array([0.0, 8.2, 8.0]) @ view.T
    centre = (S * 0.5 - focal * look[0] / (eye_z - look[2]), S * 0.5 + focal * look[1] / (eye_z - look[2]))
    col, nrm, pos, hit, project, zb, texel_id, which = render(quads, textures, view, eye_z, focal, centre)
    world = pos @ view  # back from the camera's space
    nw = nrm @ view
    albedo = col ** 2.2

    # ---- the light, as in a horror film: one hard cold lamp from high in front, everything else left to the dark,
    # the green fire of the braziers behind him, and a faint green from below
    lamp = np.array([-0.30, 0.80, 0.52])
    lamp = lamp / np.linalg.norm(lamp)
    lx = np.cross([0.0, 1.0, 0.0], lamp)
    lx = lx / np.linalg.norm(lx)
    light_view = np.stack([lx, np.cross(lamp, lx), lamp])
    sm, per = 2048, 2048 / 150.0
    mid = np.array([0.0, 8.0, 6.0]) @ light_view.T
    lc = (sm / 2 - per * mid[0], sm / 2 + per * mid[1])
    depth = render(quads, textures, light_view, 0.0, per, lc, n_px=sm, parallel=True)[5]
    lp = world @ light_view.T
    sx, sy = lc[0] + per * lp[..., 0], lc[1] - per * lp[..., 1]
    shadow = np.zeros(hit.shape, np.float32)
    taps = [(dx, dy) for dx in (-1.3, 0, 1.3) for dy in (-1.3, 0, 1.3)]
    for dx, dy in taps:
        ix = np.clip((sx + dx).astype(int), 0, sm - 1)
        iy = np.clip((sy + dy).astype(int), 0, sm - 1)
        shadow += (lp[..., 2] >= depth[iy, ix] - 0.45)
    shadow /= len(taps)
    off = world - np.array([0.0, 9.0, 4.0])
    away = np.linalg.norm(off - (off @ lamp)[..., None] * lamp, axis=-1)
    cone = np.clip(1 - (away - 13) / 22, 0, 1) ** 2  # the lamp's pool of light, on him
    key = np.clip(nw @ lamp, 0, 1) * shadow * cone
    light = key[..., None] * np.array([0.92, 1.0, 1.08]) * 2.6

    fires = [np.array([s * 18.0, 20.0, -4.5]) for s in (-1, 1)]
    for f in fires:
        to = f - world
        dist = np.linalg.norm(to, axis=-1, keepdims=True)
        facing = np.clip(((nw * to).sum(-1, keepdims=True) / np.maximum(dist, 1e-6)) * 0.85 + 0.15, 0, 1)
        light = light + facing * (3.0 / (1 + (dist / 11.0) ** 2)) * np.array([0.22, 1.0, 0.34])
    hands = np.array([0.0, 5.0, 13.5])  # the magic gathered in his clasped hands lights him from below
    to = hands - world
    dist = np.linalg.norm(to, axis=-1, keepdims=True)
    facing = np.clip((nw * to).sum(-1, keepdims=True) / np.maximum(dist, 1e-6), 0, 1)
    light = light + facing * (1.7 / (1 + (dist / 6.5) ** 2)) * np.array([0.25, 1.0, 0.36])
    below = np.array([0.0, -0.62, 0.78])
    light = light + np.clip(nw @ below, 0, 1)[..., None] * np.array([0.05, 0.30, 0.10])
    rim = np.clip(1 - nrm[..., 2], 0, 1) ** 3
    light = light + rim[..., None] * np.array([0.06, 0.34, 0.12])
    # what little the dark keeps, less in the corners and where things meet
    z = np.where(hit, zb, zb[hit].min()).astype(np.float32)
    near = cv2.GaussianBlur(z, (0, 0), 22)
    ao = 1 - 0.8 * np.clip((near - z) / 3.5, 0, 1)
    light = light * (0.45 + 0.55 * ao[..., None]) + np.array([0.030, 0.050, 0.048]) * ao[..., None]
    # the light is flat on each texel, as the game's own: every pixel of a skin or a block is one shade
    _, inv = np.unique(texel_id[hit], return_inverse=True)
    count = np.bincount(inv)
    seen = light[hit]
    light[hit] = np.stack([np.bincount(inv, weights=seen[:, k]) / count for k in range(3)], 1)[inv]

    lit = albedo * light * 1.7
    lit = lit / (1 + lit * 0.5)
    figure = np.clip(lit, 0, 1) ** (1 / 2.2)
    # his eyes burn: the skin's own eye pixels, lit from within
    face = hit & (which[..., 0] == 0) & (which[..., 2] == 12)
    figure[face & np.isin(which[..., 1], (10, 13))] = (0.86, 1.0, 0.88)
    figure[face & np.isin(which[..., 1], (9, 14))] = (0.30, 0.95, 0.40)

    # ---- everything that glows is drawn in big square pixels (G to the picture's side), in a few flat steps
    G = 128
    cell = S / G

    def blocky(a):
        return cv2.resize(np.ascontiguousarray(a, dtype=np.float32), (S, S), interpolation=cv2.INTER_NEAREST)

    def steps(a, n):
        return np.floor(np.clip(a, 0, 1) * n + 0.5) / n

    back = blocky(cv2.resize(backdrop(rnd, (0.5, 0.25)), (G, G), interpolation=cv2.INTER_AREA))
    m = hit[..., None].astype(np.float32)
    img = back * (1 - m) + figure * m

    gy, gx = (np.mgrid[0:G, 0:G].astype(np.float32) + 0.5) * cell
    haze = noise(rnd, G, (3, 7, 15, 31))
    glow = np.zeros((G, G, 3), np.float32)
    green = np.array([0.25, 1.0, 0.36])
    for f in fires:  # the braziers' flames
        fs, fw, _ = project(f[None, :])
        fx, fy, r = float(fs[0, 0]), float(fs[0, 1]), float(focal * 2.2 / fw[0])
        d = np.hypot((gx - fx) / r, (gy - fy) / (r * 1.5))
        tongue = np.hypot((gx - fx) / (r * 0.5), (gy - (fy - r * 0.8)) / (r * 1.6))
        glow += steps(np.exp(-(d / 2.6) ** 2), 4)[..., None] * green * 0.30
        glow += (d < 1)[..., None] * np.array([0.30, 0.95, 0.38]) * 0.85
        glow = np.where((tongue < 1)[..., None], np.array([0.82, 1.0, 0.84], np.float32), glow)
    hs, hw, _ = project(hands[None, :])  # the magic in his hands
    hx, hy, r = float(hs[0, 0]), float(hs[0, 1]), float(focal * 1.5 / hw[0])
    d = np.hypot(gx - hx, gy - hy) / r
    glow += steps(np.exp(-(d / 2.4) ** 2), 4)[..., None] * green * 0.30
    glow += (d < 0.75)[..., None] * np.array([0.55, 0.95, 0.60])
    sp = Image.new("L", (G, G), 0)
    ds = ImageDraw.Draw(sp)
    for k in range(7):
        ang = k * 2 * math.pi / 7 + rnd.random() * 0.6
        x, y = hx / cell, hy / cell
        pts = [(x, y)]
        for _ in range(5):
            a2 = ang + (rnd.random() - 0.5) * 1.2
            x += math.cos(a2) * r / cell * 0.34
            y += math.sin(a2) * r / cell * 0.34
            pts.append((x, y))
        ds.line(pts, fill=255, width=1)
    sparks = (np.asarray(sp, np.float32) > 127).astype(np.float32)
    round_them = cv2.dilate(sparks, np.ones((3, 3), np.uint8)) - sparks
    glow += sparks[..., None] * np.array([0.80, 1.0, 0.82]) + round_them[..., None] * green * 0.35
    for ex in eyes:  # the light of his eyes on the air before them
        es, ew, _ = project(ex[None, :])
        r = float(focal * 0.9 / ew[0])
        d = np.hypot(gx - es[0, 0], gy - es[0, 1]) / r
        glow += steps(np.exp(-(d / 1.6) ** 2), 3)[..., None] * green * 0.16
    top = np.array([S * 0.30, -S * 0.25])  # the lamp's shaft through the haze
    aim = project(np.array([[0.0, 12.0, 5.0]]))[0][0]
    axis = (aim - top) / np.linalg.norm(aim - top)
    along = (gx - top[0]) * axis[0] + (gy - top[1]) * axis[1]
    across = np.abs((gx - top[0]) * -axis[1] + (gy - top[1]) * axis[0])
    shaft = np.clip(1 - across / (0.05 * S + along * 0.26), 0, 1) ** 1.5 * np.clip(1 - along / (S * 1.15), 0, 1)
    glow += steps(shaft * (0.45 + 0.55 * haze), 6)[..., None] * np.array([0.55, 0.68, 0.70]) * 0.15
    mist = np.clip((gy / S - 0.70) / 0.30, 0, 1) ** 1.5 * (0.3 + 0.7 * haze)  # mist over the floor
    glow += steps(mist, 5)[..., None] * np.array([0.05, 0.16, 0.10]) * 0.5
    img += blocky(glow)
    # the corners fall away, the blacks are held down
    vig = 1 - 0.78 * np.clip(np.hypot(gx / S - 0.5, gy / S - 0.47) / 0.74, 0, 1) ** 2.2
    img = np.clip(img, 0, 1) * blocky(steps(vig, 12))[..., None]
    img = np.clip((img - 0.012) * 1.04, 0, 1) ** 1.06
    big = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8), "RGB")

    targets = ((1024, os.path.join(ROOT, "curseforge", "icon.png")),
               (512, os.path.join(RES, "enhanced_logo.png")),
               (128, os.path.join(RES, "pack.png")))
    for size, path in targets:
        if out_dir:
            path = os.path.join(out_dir, os.path.basename(path))
        im = big.resize((size, size), Image.LANCZOS)
        if size == 128:
            im = im.filter(ImageFilter.UnsharpMask(radius=1.0, percent=70, threshold=0))
        im.convert("RGBA").save(path)
        print(path, im.size)


if __name__ == "__main__":
    main()
