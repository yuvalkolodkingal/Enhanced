"""The ready-made hologram symbols (3.46): our own simple drawings for the teams and organisations of the Marvel Cinematic
Universe, written as SVG files (64x64) that the mod's own SvgPixels turns into pixels, and their list in
hologram/HologramSymbols.java. Run from the repository's root."""
import math, os, re
OUT = 'src/main/resources/assets/enhanced/hologram_symbols/'
LIST = 'src/main/java/com/kolodkingal/enhanced/hologram/HologramSymbols.java'
S = {}

def f(v): return ('%.2f' % v).rstrip('0').rstrip('.')
def pts(p): return ' '.join(f(x) + ',' + f(y) for x, y in p)
def poly(p, c): return f'<polygon points="{pts(p)}" fill="{c}"/>'
def mirror(p): return [(64 - x, y) for x, y in p]
def both(p, c): return poly(p, c) + poly(mirror(p), c)
def path(d, c, extra=''): return f'<path d="{d}" fill="{c}"{extra}/>'
def line(d, c, w, cap='round'): return f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="{cap}" stroke-linejoin="round"/>'
def disc(x, y, r, c): return f'<circle cx="{f(x)}" cy="{f(y)}" r="{f(r)}" fill="{c}"/>'
def ring(x, y, r, c, w): return f'<circle cx="{f(x)}" cy="{f(y)}" r="{f(r)}" fill="none" stroke="{c}" stroke-width="{w}"/>'
def rect(x, y, w, h, c, r=0): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{c}"/>'
def star(x, y, r, c, n=5, inner=0.4, turn=-90.0):
    return poly([(x + (r if i % 2 == 0 else r * inner) * math.cos(math.radians(turn + i * 180 / n)),
                  y + (r if i % 2 == 0 else r * inner) * math.sin(math.radians(turn + i * 180 / n))) for i in range(2 * n)], c)
def turned(s, a, x=32, y=32): return f'<g transform="rotate({f(a)} {x} {y})">{s}</g>'
def gone(s, x, y, k=1): return f'<g transform="translate({f(x)} {f(y)}) scale({k})">{s}</g>'
FONT = {'A': '.#.#.####.##.#', 'B': '##.#.###.#.###.', 'C': '.###..#..#...##', 'D': '##.#.##.##.###.', 'E': '####..##.#..###', 'F': '####..##.#..#..',
        'G': '.###..#.##.#.##', 'H': '#.##.#####.##.#', 'I': '###.#..#..#.###', 'K': '#.##.###.#.##.#', 'L': '#..#..#..#..###', 'M': '#.#####.##.##.#',
        'N': '##.#.##.##.##.#', 'O': '.#.#.##.##.#.#.', 'P': '##.#.###.#..#..', 'R': '##.#.###.#.##.#', 'S': '.###...#...###.', 'T': '###.#..#..#..#.',
        'U': '#.##.##.##.####', 'V': '#.##.##.##.#.#.', 'W': '#.##.##.#####.#', 'X': '#.##.#.#.#.##.#', 'Y': '#.##.#.#..#..#.', '&': '.#.#.#.#.#.#.##', '4': '#.##.####..#..#',
        '-': '......###......'}
FONT['A'] = '.#.#.#####.##.#'
def word(t, x, y, k, c, h=None):
    """Letters of 3x5 squares of side k (h: their height)."""
    h = h or k
    out = ''
    for n, ch in enumerate(t):
        for i, on in enumerate(FONT[ch]):
            if on == '#':
                out += rect(f(x + (n * 4 + i % 3) * k), f(y + i // 3 * h), f(k + .02), f(h + .02), c)
    return out
def snap(v): return round(v * .75) / .75 # (to the 48 pixels a side they are shown with)
def mid(t, y, k, c, h=None): return word(t, snap(32 - (len(t) * 4 - 1) * k / 2), snap(y), k, c, h)
def add(i, en, he, *parts): S[i] = (en, he, ''.join(parts))

GOLD, DGOLD, RED, DRED, BLUE, NAVY, SKY = '#f2b632', '#a9741a', '#d4202a', '#8a1119', '#2f6fd6', '#1c2f5c', '#6fd0ff'
WHITE, PALE, GREY, DARK, GREEN, PURPLE, ORANGE = '#f4f7fa', '#cfd8e2', '#8b98a8', '#39424f', '#38b45a', '#8d4be0', '#f07a1e'

def aship(c): # the Avengers' A with the arrow in its bar
    return (path('M24 54 L37 8 L47 8 L47 54 L38.5 54 L38.5 42 L31 42 L27.5 54 Z M33 34.5 L38.5 34.5 L38.5 19 Z', c, ' fill-rule="evenodd"')
            + poly([(38, 34.5), (52, 34.5), (52, 30), (60.5, 38.2), (52, 46.5), (52, 42), (38, 42)], c))
def orbit(c, w=6): return line('M44 9.2 A25 25 0 1 0 49 50.5', c, w, 'butt')
add('avengers', 'The Avengers', 'הנוקמים', orbit('#5b9cf0'), aship(WHITE))
add('new_avengers', 'The New Avengers', 'הנוקמים החדשים', orbit(GOLD), aship('#ffe9ae'), star(11, 11, 9, ORANGE, 6, .35))
add('young_avengers', 'The Young Avengers', 'הנוקמים הצעירים', orbit(PURPLE), aship('#ff8fd0'), star(53, 12, 9, '#ffe066'))
add('thunderbolts', 'Thunderbolts*', 'ת\'אנדרבולטס*', poly([(36, 2), (10, 36), (27, 36), (18, 62), (50, 26), (32, 26), (44, 2)], '#ffd23c'), star(53, 50, 11, RED, 6, .3))
add('revengers', 'The Revengers', 'הנוקמנים', ring(32, 32, 28, '#3fa7a0', 5), word('R', 20, 12, 8, '#f2e7c0'), line('M10 52 L54 10', RED, 4))
add('guardians', 'Guardians of the Galaxy', 'שומרי הגלקסיה', star(32, 30, 30, '#e2592a', 8, .55), disc(32, 30, 17, NAVY), star(32, 30, 15, GOLD, 4, .3), both([(2, 26), (19, 32), (22, 42), (8, 38)], GOLD), poly([(24, 50), (40, 50), (32, 63)], '#e2592a'))
add('guardians_multiverse', 'Guardians of the Multiverse', 'שומרי המולטיוורס', path('M2 32 Q32 2 62 32 Q32 62 2 32 Z', '#5a3fd0'), disc(32, 32, 14, '#c9b6ff'), star(32, 32, 14, WHITE, 4, .28), ring(32, 32, 14, '#1d1446', 3))
add('fantastic_four', 'The Fantastic Four', 'ארבעת המופלאים', disc(32, 32, 30, '#58b6f2'), disc(32, 32, 24, WHITE), path('M38 50 L38 42 L16 42 L16 36 L34 14 L45 14 L45 35 L50 35 L50 42 L45 42 L45 50 Z M38 35 L38 23 L27.5 35 Z', '#1d62b8', ' fill-rule="evenodd"'))
add('x_men', 'The X-Men', 'האקס-מן', disc(32, 32, 30, '#16181d'), ring(32, 32, 27, '#ffcf24', 5), poly([(10, 14), (19, 8), (54, 50), (45, 56)], '#ffcf24'), poly([(54, 14), (45, 8), (10, 50), (19, 56)], '#ffcf24'))
add('defenders', 'The Defenders', 'המגינים', path('M6 6 L58 6 L58 32 Q56 50 32 62 Q8 50 6 32 Z', DRED), path('M19 15 L33 15 Q48 17 48 32 Q48 46 33 49 L19 49 Z M27 23 L27 41 L32 41 Q40 39 40 32 Q40 25 32 23 Z', WHITE, ' fill-rule="evenodd"'))
add('eternals', 'The Eternals', 'הנצחיים', ring(32, 32, 28, GOLD, 4), ring(32, 32, 9, GOLD, 4), ''.join(turned(line('M32 4 L32 21', GOLD, 3) + ring(32, 13, 5, '#ffe7a0', 2.5), a) for a in range(0, 360, 60)))
add('illuminati', 'The Illuminati', 'האילומינטי', poly([(32, 3), (62, 56), (2, 56)], '#d9a92c'), poly([(32, 15), (52, 50), (12, 50)], '#1f2430'), path('M17 41 Q32 26 47 41 Q32 54 17 41 Z', WHITE), disc(32, 41, 6, '#2b7de0'))
add('midnight_sons', 'The Midnight Sons', 'בני חצות', path('M40 4 A29 29 0 1 0 60 42 A23 23 0 1 1 40 4 Z', '#b9c6e8'), star(46, 24, 14, '#e0322b', 8, .45), disc(46, 24, 5, GOLD))
add('howling_commandos', 'The Howling Commandos', 'הקומנדו המייללים', both([(2, 20), (25, 26), (25, 42), (18, 42), (16, 37), (10, 37), (9, 31), (4, 30)], '#e6d9a8'), disc(32, 34, 15, BLUE), ring(32, 34, 13, WHITE, 3), star(32, 34, 10, WHITE), rect(17, 52, 30, 5, RED))
add('dora_milaje', 'The Dora Milaje', 'הדורה מילאז\'', ''.join(turned(rect(30.4, 16, 3.2, 46, '#b07a35') + poly([(32, 0), (37, 9), (32, 18), (27, 9)], '#d7dde4'), a) for a in (-32, 32)), path('M18 27 L32 21 L46 27 L44 45 L32 55 L20 45 Z', '#c0202c'), ring(32, 37, 6, GOLD, 3))
add('valkyrie', 'The Valkyrie', 'הוולקיריות', both([(2, 10), (27, 22), (27, 34), (20, 36), (18, 30), (12, 29), (11, 23), (5, 21)], WHITE), poly([(29, 14), (32, 8), (35, 14), (35, 54), (32, 63), (29, 54)], SKY), rect(22, 20, 20, 5, GOLD), rect(29.5, 4, 5, 16, GOLD, 2))
add('warriors_three', 'The Warriors Three', 'שלושת הלוחמים', ''.join(turned(rect(29.5, 4, 5, 40, c) + poly([(29.5, 4), (32, -1), (34.5, 4)], c) + rect(25, 44, 14, 4, GOLD) + rect(30, 48, 4, 9, DGOLD), a, 32, 44) for a, c in ((-38, PALE), (38, PALE), (0, WHITE))))
add('asgard', 'Asgard', 'אסגרד', ''.join(f'<path d="M32 {y0} L{x1} {y1} L{x2} {y1} Z" fill="none" stroke="{c}" stroke-width="4.5" stroke-linejoin="miter"/>' for y0, x1, x2, y1, c in ((6, 47, 17, 32, GOLD), (21, 37, 7, 48, '#ffdf7e'), (21, 57, 27, 48, '#d08f22'))))
add('einherjar', 'The Einherjar', 'האיינהריאר', both([(20, 30), (6, 22), (2, 4), (11, 15), (24, 20)], '#ffe7a0'), path('M16 36 Q16 14 32 12 Q48 14 48 36 L46 58 L37 62 L37 42 L32 38 L27 42 L27 62 L18 58 Z', GOLD), rect(30, 14, 4, 22, DGOLD), both([(20, 38), (28, 40), (27, 44), (20, 43)], DARK))
add('masters_mystic_arts', 'Masters of the Mystic Arts', 'מאסטרי האמנויות המיסטיות', disc(32, 32, 30, '#3a1d08'), ring(32, 32, 28, ORANGE, 4), line('M12 12 Q40 24 52 52', '#ffb648', 4), line('M30 4 Q46 26 32 60', '#ffb648', 4), line('M4 34 Q28 22 60 34', '#ffb648', 4), line('M10 50 Q30 46 50 12', '#ffb648', 4))
add('x_con', 'X-Con Security', 'אקס-קון אבטחה', path('M4 8 Q32 -4 60 8 L60 32 Q56 52 32 62 Q8 52 4 32 Z', '#2f7bd0'), poly([(16, 10), (26, 10), (48, 38), (38, 38)], WHITE), poly([(48, 10), (38, 10), (16, 38), (26, 38)], WHITE), mid('CON', 42, 1.333, '#ffe066', 2.667))

feathers = lambda c: both([(4, 24), (27, 27), (27, 32), (6, 30)], c) + both([(7, 33), (27, 35), (27, 40), (11, 39)], c) + both([(12, 42), (27, 43), (27, 48), (18, 48)], c)
def wing(c): # the eagle's wing: three long feathers, one under the other
    return (both([(3, 14), (24, 20), (27, 26), (27, 31), (9, 25), (4, 20)], c) + both([(7, 28), (27, 34), (27, 39), (14, 36)], c) + both([(13, 40), (27, 42), (27, 47), (20, 46)], c))
add('shield', 'S.H.I.E.L.D.', 'ש.י.ל.ד.', disc(32, 32, 31, WHITE), disc(32, 32, 27, '#1b2836'), wing(WHITE), path('M28 24 Q24 12 32 8 Q40 8 43 15 L37 15.5 Q37 20 36 24 L36 48 L42 56 L32 54 L22 56 L28 48 Z', WHITE), disc(34, 12.5, 1.4, '#1b2836'))
add('sword', 'S.W.O.R.D.', 'ס.ו.ו.ר.ד.', disc(32, 32, 31, '#3d86c6'), disc(32, 32, 27, '#101c2c'), poly([(29, 20), (35, 20), (35, 52), (32, 58), (29, 52)], WHITE), rect(20, 18, 24, 4, WHITE), rect(30, 7, 4, 12, WHITE), both([(5, 26), (26, 26), (26, 31), (9, 33)], SKY), both([(10, 36), (26, 34), (26, 39), (15, 42)], SKY))
tent = lambda d: line(d, RED, 4.6)
add('hydra', 'Hydra', 'הידרה', ''.join(tent(d) + f'<g transform="translate(64 0) scale(-1 1)">{tent(d)}</g>' for d in ('M27 32 Q16 42 8 34 Q3 26 9 21', 'M28 35 Q20 52 10 50 Q5 48 6 43', 'M30 36 Q29 56 20 60 Q15 61 13 57')), path('M17 18 Q17 3 32 3 Q47 3 47 18 Q47 26 41 29 L41 37 L23 37 L23 29 Q17 26 17 18 Z', RED), disc(25.5, 19, 4.3, '#1a0508'), disc(38.5, 19, 4.3, '#1a0508'), poly([(32, 23), (35, 28), (29, 28)], '#1a0508'), rect(27, 32, 2, 5, '#1a0508'), rect(31, 32, 2, 5, '#1a0508'), rect(35, 32, 2, 5, '#1a0508'))
add('strike', 'S.T.R.I.K.E.', 'ס.ט.ר.י.י.ק.', ring(32, 32, 28, PALE, 4), poly([(8, 20), (34, 24), (56, 12), (38, 32), (56, 30), (40, 40), (48, 42), (30, 54), (34, 42), (22, 44), (30, 34), (16, 34), (26, 28)], '#e6edf5'), disc(48, 18, 2, DARK))
add('ssr', 'Strategic Scientific Reserve', 'המילואים המדעיים האסטרטגיים', disc(32, 32, 30, '#6b5a2e'), ring(32, 32, 27, '#e8d48a', 3), both([(6, 20), (26, 22), (26, 31), (18, 33), (12, 28)], '#e8d48a'), star(32, 22, 12, WHITE), mid('SSR', 38, 2.667, '#e8d48a'))
add('damage_control', 'Damage Control', 'בקרת נזקים', poly([(32, 2), (59, 17), (59, 47), (32, 62), (5, 47), (5, 17)], '#20262e'), path('M14 34 Q14 16 32 16 Q50 16 50 34 Z', '#ffc21f'), rect(9, 34, 46, 5, '#ffdb70', 2), rect(29, 12, 6, 20, '#ffdb70'), mid('DC', 42.67, 2.667, WHITE))
add('nova_corps', 'Nova Corps', 'חיל נובה', star(32, 32, 31, GOLD, 8, .5), star(32, 32, 21, NAVY, 8, .6), star(32, 32, 15, '#ffe9a6', 4, .3), disc(32, 32, 4, BLUE))
add('tva', 'Time Variance Authority', 'רשות שונות הזמן', path('M12 4 L52 4 Q62 4 62 14 L62 50 Q62 60 52 60 L12 60 Q2 60 2 50 L2 14 Q2 4 12 4 Z', '#c8641c'), mid('TVA', 14.67, 4, '#ffe9c4', 6.667))
def globe(c, w=3): return ring(32, 32, 20, c, w) + f'<ellipse cx="32" cy="32" rx="9" ry="20" fill="none" stroke="{c}" stroke-width="{w}"/>' + line('M12 32 L52 32', c, w) + line('M16 21 L48 21', c, w) + line('M16 43 L48 43', c, w)
add('grc', 'Global Repatriation Council', 'המועצה העולמית להשבה', globe('#57c0e8'), line('M5 18 A30 30 0 0 1 54 11', WHITE, 4), poly([(50, 3), (61, 14), (47, 18)], WHITE), line('M59 46 A30 30 0 0 1 10 53', WHITE, 4), poly([(14, 61), (3, 50), (17, 46)], WHITE))
laurel = ''.join(f'<ellipse cx="{f(32 + 27 * math.cos(math.radians(a)))}" cy="{f(32 + 27 * math.sin(math.radians(a)))}" rx="5.5" ry="2.8" fill="#e8c55a" transform="rotate({a + 60 if a < 90 else a - 60 + 180} {f(32 + 27 * math.cos(math.radians(a)))} {f(32 + 27 * math.sin(math.radians(a)))})"/>' for a in (-35, -12, 11, 34, 57, 123, 146, 169, 192, 215))
add('world_security_council', 'World Security Council', 'מועצת הביטחון העולמית', f'<g transform="translate(6.4 6.4) scale(.8)">{globe("#8fc3ff", 3.4)}</g>', laurel)
add('socc', 'Strategic Operations Command Center', 'מרכז הפיקוד למבצעים אסטרטגיים', star(32, 33, 32, '#4c5b3c', 5, .62), star(32, 33, 19, '#f1e7b6'), ring(32, 33, 8, RED, 3))
add('wakanda', 'Wakanda', 'וואקנדה', path('M8 2 L22 14 L42 14 L56 2 L57 32 L48 52 L32 62 L16 52 L7 32 Z', '#22222c'), both([(8, 2), (20, 14), (11, 22)], PURPLE), both([(14, 28), (28, 36), (26, 42), (17, 38)], '#c9a6ff'), poly([(27, 46), (37, 46), (32, 52)], PALE), line('M32 16 L32 28', PURPLE, 3))
add('war_dogs', 'The War Dogs', 'כלבי המלחמה', path('M6 4 L24 16 L40 16 L58 4 L54 34 L40 46 L36 60 L28 60 L24 46 L10 34 Z', '#3a6fd8'), both([(16, 24), (28, 30), (25, 35), (17, 31)], WHITE), poly([(27, 50), (37, 50), (32, 58)], '#101726'), line('M32 20 L32 42', '#9fd0ff', 3))
add('talokan', 'Talokan', 'טאלוקן', ring(32, 32, 28, '#19a39a', 4), line('M14 44 L14 30 Q14 16 32 16 Q50 16 50 32 Q50 44 38 44 Q28 44 28 36 Q28 29 35 29', '#e9b23a', 5), both([(4, 20), (14, 10), (16, 20)], '#37e0cf'), disc(21, 50, 3, '#e9b23a'), disc(32, 52, 3, '#e9b23a'), disc(43, 50, 3, '#e9b23a'))

add('oxe', 'O.X.E. Group', 'קבוצת O.X.E.', star(32, 32, 31, '#f5b81c', 12, .8), disc(32, 32, 22, '#14171e'), mid('OXE', 22, 2.667, '#ffe08a', 4))
add('stark_industries', 'Stark Industries', 'תעשיות סטארק', word('STARK', 6.67, 18.67, 2.667, WHITE, 5.333), poly([(2, 50), (62, 50), (62, 54), (2, 54)], RED), poly([(2, 9), (62, 9), (62, 13), (2, 13)], PALE))
add('hammer_industries', 'Hammer Industries', 'תעשיות האמר', disc(32, 32, 30, '#c8cdd4'), disc(32, 32, 26, '#27324a'), rect(28.5, 26, 7, 30, '#d8a15a', 1), path('M14 12 L46 12 L54 20 L46 27 L14 27 Z', WHITE))
add('pym', 'Pym Technologies', 'טכנולוגיות פים', poly([(32, 2), (58, 17), (58, 47), (32, 62), (6, 47), (6, 17)], '#b51f26'), disc(32, 17, 6, WHITE), disc(32, 29, 5.5, WHITE), f'<ellipse cx="32" cy="45" rx="7.5" ry="10" fill="{WHITE}"/>', ''.join(line(d, WHITE, 2.6) + f'<g transform="translate(64 0) scale(-1 1)">{line(d, WHITE, 2.6)}</g>' for d in ('M29 12 L23 6', 'M28 28 L18 22', 'M28 31 L16 34', 'M28 34 L18 46')))
add('aim', 'Advanced Idea Mechanics', 'א.י.מ. (A.I.M.)', poly([(32, 2), (59, 17), (59, 47), (32, 62), (5, 47), (5, 17)], '#ffcf24'), poly([(32, 8), (54, 20), (54, 44), (32, 56), (10, 44), (10, 20)], '#1d1f24'), mid('AIM', 22, 2.667, '#ffcf24', 4))
add('roxxon', 'Roxxon Corporation', 'תאגיד רוקסון', path('M32 2 Q56 30 56 42 Q54 62 32 62 Q10 62 8 42 Q8 30 32 2 Z', '#d22a1f'), path('M32 20 Q46 36 46 44 Q45 55 32 55 Q19 55 18 44 Q18 36 32 20 Z', '#ffb02e'), poly([(20, 32), (27, 32), (44, 54), (37, 54)], WHITE), poly([(44, 32), (37, 32), (20, 54), (27, 54)], WHITE))
add('daily_bugle', 'The Daily Bugle', 'הדיילי ביוגל', poly([(38, 22), (60, 6), (60, 46), (38, 32)], GOLD), rect(6, 23, 36, 8, GOLD), rect(2, 20, 6, 14, '#ffe08a', 2), line('M14 31 Q12 44 24 44 L34 44 Q42 42 38 31', GOLD, 4.5), rect(20, 15, 4, 8, '#ffe08a'), rect(28, 15, 4, 8, '#ffe08a'), mid('DB', 49.33, 2.667, WHITE))
add('whih', 'WHIH World News', 'WHIH חדשות העולם', rect(2, 10, 60, 32, '#c81e2b', 3), word('WHIH', 2.67, 16, 4, WHITE, 4), rect(2, 46, 60, 9, '#1c3f86', 2), rect(6, 49, 34, 3, WHITE), rect(44, 49, 14, 3, SKY))
add('feast', 'F.E.A.S.T.', 'פ.י.ס.ט. (F.E.A.S.T.)', path('M32 34 Q8 20 14 8 Q24 -2 32 11 Q40 -2 50 8 Q56 20 32 34 Z', '#e8404a'), path('M6 38 L58 38 Q56 60 32 60 Q8 60 6 38 Z', '#3b8fd0'), rect(4, 35, 56, 5, WHITE, 2))
add('glkh', 'Goodman, Lieber, Kurtzberg & Holliway', 'גודמן, ליבר, קורצברג והולוויי', line('M32 6 L32 54', GOLD, 4), line('M8 14 L56 14', GOLD, 4), both([(2, 34), (22, 34), (12, 42)], GOLD), line('M12 14 L4 34 M12 14 L20 34 M52 14 L44 34 M52 14 L60 34', GOLD, 2), rect(18, 54, 28, 6, '#2f8f4c', 2), disc(32, 8, 5, '#2f8f4c'))
add('bestman_salvage', 'Bestman Salvage', 'גרוטאות בסטמן', line('M32 2 L32 24', GREY, 5), path('M28 22 L36 22 L36 32 Q48 36 46 48 Q42 62 28 60 Q17 57 17 46 L24 46 Q25 53 31 53.5 Q39 53 39 45 Q38 39 28 38 Z', '#e88a24'), rect(20, 8, 24, 10, '#f3c33a', 2))
add('tivan_group', 'The Tivan Group', 'קבוצת טיוואן', poly([(32, 2), (60, 18), (60, 46), (32, 62), (4, 46), (4, 18)], '#7c2436'), poly([(32, 9), (54, 21), (32, 33), (10, 21)], '#e9b9c4'), rect(28.5, 24, 7, 31, '#f5dfe4'), rect(18, 24, 28, 6, '#f5dfe4'))
add('fisk', 'Kingpin\'s Empire', 'האימפריה של קינגפין', poly([(4, 46), (2, 14), (18, 30), (32, 6), (46, 30), (62, 14), (60, 46)], '#f0f2f5'), rect(4, 50, 56, 8, '#f0f2f5', 1), disc(18, 54, 3, RED), disc(32, 54, 3, RED), disc(46, 54, 3, RED))

add('ten_rings', 'The Ten Rings', 'עשר הטבעות', ''.join(ring(32 + 24.5 * math.cos(math.radians(a)), 32 + 24.5 * math.sin(math.radians(a)), 6, '#4f9bf5' if n % 2 else GOLD, 3) for n, a in enumerate(range(-90, 270, 36))), turned(rect(30, 15, 4, 34, WHITE), 45), turned(rect(30, 15, 4, 34, WHITE), -45))
def hand(c, x=0, y=0):
    return (rect(18.5, 31, 27.9, 21, c, 7) + rect(18.5, 11, 5.4, 26, c, 2.7) + rect(26, 5, 5.4, 30, c, 2.7) + rect(33.5, 7, 5.4, 28, c, 2.7) + rect(41, 14, 5.4, 24, c, 2.7)
            + turned(rect(9, 27, 5.6, 22, c, 2.8), -38, 14, 40) + rect(26, 48, 13, 10, c, 3))
add('flag_smashers', 'The Flag Smashers', 'מנפצי הדגלים', rect(2, 2, 60, 60, '#15181d', 4), hand('#e5322e'))
add('the_hand', 'The Hand', 'היד', disc(32, 32, 31, '#a3121b'), gone(hand('#16080a'), 3.6, 4.6, .88))
add('power_broker', 'The Power Broker', 'סוחר הכוח', path('M10 10 Q32 -2 54 10 L50 38 Q46 52 32 62 Q18 52 14 38 Z', '#dbe2ea'), both([(15, 22), (29, 26), (27, 34), (17, 31)], '#14181f'), poly([(32, 30), (36, 43), (28, 43)], GREY), rect(23, 48, 18, 3.5, '#14181f'), line('M32 4 L32 18', '#2bd47d', 4))
add('ravagers', 'The Ravagers', 'הבוזזים', path('M32 2 Q40 16 54 20 Q46 28 50 42 Q42 42 40 50 Q36 52 32 62 Q28 52 24 50 Q22 42 14 42 Q18 28 10 20 Q24 16 32 2 Z', '#d9401f'), path('M32 16 Q36 26 44 28 Q38 34 32 50 Q26 34 20 28 Q28 26 32 16 Z', '#ffb13a'))
add('red_room', 'The Red Room and its Black Widows', 'החדר האדום והאלמנות השחורות', disc(32, 32, 30, '#17171c'), poly([(16, 8), (48, 8), (35, 32), (48, 56), (16, 56), (29, 32)], '#e01f2a'))
stones = (('#3a7bf0', -90), ('#e2302c', -30), ('#9a45e8', 30), ('#3cc45c', 90), ('#f08a24', 150), ('#ffd83a', 210))
add('black_order', 'The Black Order, Children of Thanos', 'המסדר השחור, ילדי תאנוס', ring(32, 32, 24, DGOLD, 7), ''.join(disc(32 + 24 * math.cos(math.radians(a)), 32 + 24 * math.sin(math.radians(a)), 7, c) for c, a in stones), path('M22 20 L42 20 L44 34 L38 46 L26 46 L20 34 Z', '#7e5aa6'), both([(24, 28), (31, 31), (30, 34), (24, 32)], '#ffe08a'), line('M28 40 L28 45 M32 40 L32 45 M36 40 L36 45', '#4c3370', 1.8))
add('starforce', 'The Kree and Starforce', 'הקרי וסטארפורס', star(32, 32, 31, '#18a070', 8, .5), star(32, 32, 19, '#0d2a2a', 8, .62), star(32, 32, 14, '#c7ffe6', 4, .35))
add('skrulls', 'The Skrulls', 'הסקרולים', both([(18, 20), (2, 12), (8, 32), (19, 38)], '#2f9a48'), path('M14 18 Q32 -4 50 18 L47 42 L38 60 L26 60 L17 42 Z', '#49c065'), both([(18, 27), (29, 32), (27, 38), (19, 35)], '#8c1fb0'), line('M26 43 L26 57 M30.2 43 L30.2 58 M33.8 43 L33.8 58 M38 43 L38 57', '#1f6a31', 1.9))
add('council_of_kangs', 'The Council of Kangs', 'מועצת הקאנגים', path('M12 4 L52 4 L56 30 L46 60 L18 60 L8 30 Z', '#6a35b8'), path('M19 16 L45 16 L46 34 L40 52 L24 52 L18 34 Z', '#4fc3e8'), both([(21, 27), (30, 30), (29, 34), (22, 32)], WHITE), line('M25 36 L27 50 M39 36 L37 50', '#1b4f78', 2.2), rect(27, 42, 10, 2.6, '#1b4f78'))
add('intelligencia', 'Intelligencia', 'אינטליגנסיה', path('M8 26 Q4 2 32 2 Q60 2 56 26 Q54 36 44 38 L42 58 Q32 64 22 58 L20 38 Q10 36 8 26 Z', '#58b548'), line('M32 4 L32 24 M20 8 Q26 14 18 20 Q14 26 22 28 M44 8 Q38 14 46 20 Q50 26 42 28', '#245c1c', 2.6), both([(21, 36), (29, 39), (28, 43), (22, 41)], '#ffe066'), rect(26, 50, 12, 3, '#245c1c'))
axe = turned(rect(30, 6, 4.4, 56, '#8a5a2c') + path('M30 6 Q16 4 14 17 Q16 29 30 26 Z', PALE), -40, 32, 36)
add('marauders', 'The Marauders', 'המרודרים', f'<g transform="translate(64 0) scale(-1 1)">{axe}</g>', axe)
add('wrecking_crew', 'The Wrecking Crew', 'צוות ההריסה', line('M58 4 L30 24', '#e8b93a', 5), disc(24, 40, 21, '#5c6672'), disc(17, 32, 6, '#aab6c4'), star(50, 46, 12, ORANGE, 8, .45))
add('tracksuit_mafia', 'The Tracksuit Mafia', 'מאפיית הטרנינגים', path('M20 6 L44 6 L62 18 L56 34 L48 30 L48 60 L16 60 L16 30 L8 34 L2 18 Z', '#c21f2c'), line('M32 8 L32 60', WHITE, 2.6), line('M15 11 L7 29 M49 11 L57 29', WHITE, 3), poly([(24, 6), (40, 6), (32, 18)], WHITE))
add('zealots', 'The Zealots', 'הקנאים', disc(32, 32, 30, '#1b0c2b'), ring(32, 32, 28, '#8d3be0', 3), both([(4, 24), (30, 31), (26, 40), (14, 39)], '#ff5fd2'), both([(13, 29), (24, 33), (21, 36), (16, 35)], WHITE), poly([(32, 6), (37, 22), (32, 27), (27, 22)], '#8d3be0'), poly([(32, 58), (37, 48), (32, 43), (27, 48)], '#8d3be0'))
add('red_daggers', 'The Red Daggers', 'הפגיונות האדומים', turned(path('M32 0 Q41 20 35.5 40 L28.5 40 Q23 20 32 0 Z', '#e0262e') + rect(20, 40, 24, 5, GOLD, 2) + rect(29.5, 45, 5, 14, '#7a1a1e') + disc(32, 60, 4, GOLD), 35))
add('clandestines', 'The Clandestines', 'הנסתרים', ''.join(turned(poly([(32, 1), (35, 19), (29, 19)], '#b07cff'), a) for a in range(0, 360, 30)), ring(32, 32, 14, '#3fd6e0', 4), path('M36 24 A9 9 0 1 0 36 40 A10 10 0 0 1 36 24 Z', GOLD))
add('serpent_society', 'The Serpent Society', 'אגודת הנחש', line('M14 56 Q6 46 20 42 L42 36 Q56 30 46 21 Q38 16 28 18', '#2e9e4a', 8), path('M34 8 L16 10 Q6 18 16 26 L34 25 Z', '#43c463'), disc(19, 16, 2.4, '#ffe83a'), line('M10 18 L2 15 M10 19 L2 23', RED, 2), line('M14 56 L26 60', '#2e9e4a', 5))
add('salem_coven', 'The Salem Coven', 'קובן סיילם', ring(32, 32, 28, '#9a4be8', 4), f'<path d="M32 6 L47.3 53 L7.3 24 L56.7 24 L16.7 53 Z" fill="none" stroke="#d9a8ff" stroke-width="3.6"/>')
add('latveria', 'Latveria', 'לטבריה', path('M4 62 L6 22 Q10 2 32 2 Q54 2 58 22 L60 62 L48 62 L50 28 L14 28 L16 62 Z', '#1f7a3c'), path('M15 18 L49 18 L50 42 L42 58 L22 58 L14 42 Z', '#b6c0cb'), both([(18, 27), (29, 29), (29, 34), (19, 33)], '#10161c'), poly([(32, 30), (35, 40), (29, 40)], '#707c8a'), rect(23, 45, 18, 7, '#10161c'), line('M28 45 L28 52 M32 45 L32 52 M36 45 L36 52', '#b6c0cb', 1.6), disc(15, 22, 2, '#707c8a'), disc(49, 22, 2, '#707c8a'))
add('ultron', 'Ultron\'s Army', 'הצבא של אולטרון', both([(14, 20), (2, 6), (8, 34), (15, 40)], '#8b98a8'), path('M14 10 Q32 -2 50 10 L50 38 L42 60 L22 60 L14 38 Z', '#c3ccd6'), both([(17, 24), (30, 30), (28, 36), (18, 32)], '#ff2b22'), path('M21 42 L43 42 L39 54 L25 54 Z', '#ff2b22'), line('M27 42 L28 54 M32 42 L32 54 M37 42 L36 54', '#59636f', 2), line('M32 3 L32 26', '#59636f', 3))
add('celestials', 'The Celestials', 'הקדמונים (סלסטיאלס)', path('M12 62 L8 30 Q10 2 32 2 Q54 2 56 30 L52 62 Z', '#b3261e'), ''.join(disc(x, y, 3.6, '#ffe28a') for y in (22, 33, 44) for x in (21, 43)), path('M28 12 L36 12 L36 62 L28 62 Z', '#e0702a'))
add('ennead', 'The Ennead', 'האנאדה', path('M2 28 Q30 4 62 28 Q34 46 2 28 Z', '#e8c04a'), path('M8 28 Q30 11 55 28 Q34 40 8 28 Z', '#14213f'), disc(32, 26, 7, WHITE), line('M26 38 L22 58', '#e8c04a', 5), line('M36 38 Q44 58 56 52 Q60 46 53 45', '#e8c04a', 4), line('M6 15 Q30 -2 58 15', '#3f8fd8', 4))
add('omnipotence_city', 'Omnipotence City', 'עיר הכול-יכולים', star(32, 32, 31, '#ffe28a', 16, .78), disc(32, 32, 22, '#b87a12'), poly([(37, 8), (19, 35), (30, 35), (25, 56), (46, 28), (34, 28), (42, 8)], WHITE))

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for old in os.listdir(OUT):
        os.remove(OUT + old)
    for i, (en, he, body) in S.items():
        open(OUT + i + '.svg', 'w').write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">' + body + '</svg>\n')
    import json, collections
    for code, k in (('en_us', 0), ('he_il', 1)):
        p = f'src/main/resources/assets/enhanced/lang/{code}.json'
        t = open(p, encoding='utf-8').read()
        t = re.sub(r'  "hologram\.enhanced\.symbol\.[a-z_]+": .*\n', '', t)
        new = ''.join(f'  "hologram.enhanced.symbol.{i}": {json.dumps(v[k], ensure_ascii=False)},\n' for i, v in S.items())
        t = t.replace('{\n', '{\n', 1)
        at = t.index('  "sign.enhanced.oxe.door.1"')
        open(p, 'w', encoding='utf-8').write(t[:at] + new + t[at:])
    if os.path.exists(LIST):
        t = open(LIST).read()
        rows = ''
        row = '           '
        for n, i in enumerate(S):
            word_ = ' "' + i + '"' + (',' if n < len(S) - 1 else ');')
            if len(row + word_) > 120:
                rows += row + '\n'
                row = '           '
            row += word_
        t = re.sub(r'(List\.of\(\n)[\s\S]*?\);', lambda m: m[1] + rows + row, t, count=1)
        open(LIST, 'w').write(t)
    print(len(S), 'symbols')
