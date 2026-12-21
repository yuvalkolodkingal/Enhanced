"""A small software renderer for the block models of tools/doom (a look at them without the game): draws the boxes
of one or more model files (stacked: name@dy) as textured quads from a three-quarter view.
  python3 tools/doom/preview_model.py out.png model.json[@dy] ... [--yaw 35] [--scale 8]"""
import json, math, sys
from PIL import Image, ImageDraw

ASSETS = 'src/main/resources/assets/enhanced/'


def load(path):
    m = json.load(open(path))
    tex = m['textures']['t'].split(':')[1]
    return m['elements'], Image.open(ASSETS + 'textures/' + tex + '.png').convert('RGBA')


def render(out, specs, yaw=35.0, pitch=24.0, scale=8.0):
    quads = []
    ya, pa = math.radians(yaw), math.radians(pitch)

    def proj(x, y, z):
        x, z = x - 8, z - 8
        xr = x * math.cos(ya) - z * math.sin(ya)
        zr = x * math.sin(ya) + z * math.cos(ya)
        return xr, y * math.cos(pa) - zr * math.sin(pa), zr * math.cos(pa) + y * math.sin(pa)

    light = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.62, 'west': 0.62}
    for spec in specs:
        path, _, dy = spec.partition('@')
        dy = float(dy or 0)
        elements, tex = load(path)
        px = tex.load()
        tw, th = tex.size
        for e in elements:
            (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
            y0, y1 = y0 + dy, y1 + dy
            for face, f in e['faces'].items():
                u0, v0, u1, v1 = f['uv']
                # the face's corner, and its two edges (u along, v down), as the game lays them
                if face == 'north':
                    o, du, dv = (x1, y1, z0), (x0 - x1, 0, 0), (0, y0 - y1, 0)
                elif face == 'south':
                    o, du, dv = (x0, y1, z1), (x1 - x0, 0, 0), (0, y0 - y1, 0)
                elif face == 'west':
                    o, du, dv = (x0, y1, z0), (0, 0, z1 - z0), (0, y0 - y1, 0)
                elif face == 'east':
                    o, du, dv = (x1, y1, z1), (0, 0, z0 - z1), (0, y0 - y1, 0)
                elif face == 'up':
                    o, du, dv = (x0, y1, z0), (x1 - x0, 0, 0), (0, 0, z1 - z0)
                else:
                    o, du, dv = (x0, y0, z1), (x1 - x0, 0, 0), (0, 0, z0 - z1)
                nu = max(1, int(round(abs(u1 - u0) * tw / 16.0)))
                nv = max(1, int(round(abs(v1 - v0) * th / 16.0)))
                for i in range(nu):
                    for j in range(nv):
                        tx = min(tw - 1, max(0, int((u0 + (u1 - u0) * (i + 0.5) / nu) * tw / 16.0)))
                        ty = min(th - 1, max(0, int((v0 + (v1 - v0) * (j + 0.5) / nv) * th / 16.0)))
                        c = px[tx, ty]
                        if c[3] < 128:
                            continue
                        pts = []
                        for (a, b) in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                            pts.append(proj(*[o[k] + du[k] * a / nu + dv[k] * b / nv for k in range(3)]))
                        depth = sum(p[2] for p in pts) / 4
                        k = light[face]
                        quads.append((depth, [(p[0], p[1]) for p in pts], tuple(int(v * k) for v in c[:3])))
    quads.sort(key=lambda q: q[0])
    xs = [p[0] for q in quads for p in q[1]]
    ys = [p[1] for q in quads for p in q[1]]
    x_min, y_max = min(xs), max(ys)
    w, h = int((max(xs) - x_min) * scale) + 20, int((y_max - min(ys)) * scale) + 20
    im = Image.new('RGB', (w, h), (150, 160, 172))
    d = ImageDraw.Draw(im)
    for _, pts, c in quads:
        d.polygon([((x - x_min) * scale + 10, (y_max - y) * scale + 10) for x, y in pts], fill=c)
    im.save(out)


if __name__ == '__main__':
    args = sys.argv[1:]
    yaw, scale = 35.0, 8.0
    if '--yaw' in args:
        i = args.index('--yaw'); yaw = float(args[i + 1]); del args[i:i + 2]
    if '--scale' in args:
        i = args.index('--scale'); scale = float(args[i + 1]); del args[i:i + 2]
    render(args[0], args[1:], yaw=yaw, scale=scale)
