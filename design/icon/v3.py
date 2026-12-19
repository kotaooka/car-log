import math
import sys

OUT = sys.argv[1]
RES = "app/src/main/res/drawable/"
S, OX, OY = 0.081, 25.5, 54
P = lambda x, y: (OX + (x - 800) * S, OY + (y - 320) * S)
CX, CY = P(1240, 425)
R = 118 * S * 1.3


def path(cmds):
    return " ".join(c if isinstance(c, str) else "%.2f %.2f" % P(*c) for c in cmds)


def arc(r, a0, a1):
    p = lambda a: (CX + r * math.cos(math.radians(a)), CY + r * math.sin(math.radians(a)))
    return "M%.2f %.2fA%.2f %.2f 0 %d 1 %.2f %.2f" % (*p(a0), r, r, a1 - a0 > 180, *p(a1))


def disc(r):
    return f"M{CX - r:.2f} {CY:.2f}a{r:.2f} {r:.2f} 0 1 1 {2 * r:.2f} 0a{r:.2f} {r:.2f} 0 1 1 {-2 * r:.2f} 0Z"


TOP = ["M", (-300, 205), "L", (60, 200), "C", (170, 165), (300, 145), (410, 122), "C", (560, 92), (700, 86), (780, 112), "C", (870, 146), (935, 196), (1015, 222), "C", (1180, 200), (1330, 228), (1430, 280), "C", (1500, 312), (1552, 345), (1566, 392)]
FLOOR = CY + R * 0.86
DX = math.sqrt((R * 1.14) ** 2 - (P(0, 480)[1] - CY) ** 2)
NOTCH = f"L{CX + DX:.2f} {P(0, 480)[1]:.2f}A{R * 1.14:.2f} {R * 1.14:.2f} 0 1 0 {CX - DX:.2f} {P(0, 480)[1]:.2f}"
BODY = path(TOP + ["C", (1572, 430), (1560, 472), (1520, 480), "L", (-300, 480), "Z"])
LOW = path(["M", (-300, 400), "L", (1400, 400), "C", (1460, 408), (1520, 408), (1567, 403), "C", (1570, 440), (1558, 474), (1520, 480), "L", (-300, 480), "Z"])
WINDOW = path(["M", (300, 186), "C", (440, 140), (560, 122), (660, 122), "C", (760, 124), (850, 176), (925, 226), "L", (560, 222), "C", (440, 216), (360, 206), (300, 186), "Z"])
LAMP = path(["M", (1350, 288), "C", (1420, 288), (1490, 318), (1530, 356), "C", (1470, 362), (1395, 344), (1350, 288), "Z"])
GROUND = f"M0 {FLOOR:.2f}H108V108H0Z"
MONO = path(TOP + ["C", (1572, 430), (1560, 472), (1520, 480)]) + NOTCH + path(["L", (-300, 480), "Z"]) + WINDOW + LAMP
W = R * 0.27

fills = [(BODY, "#FFFFFF"), (LOW, "#C9D8F8"), (WINDOW, "#0A1C58"), (LAMP, "#2E6BFF"), (disc(R), "#0A1230")]
rings = [(arc(R * 0.58, 135, 405), "#3A4874"), (arc(R * 0.58, 135, 325), "#FFB03A")]
grad = '<linearGradient id="g" x1="40" y1="14" x2="68" y2="96" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#4A86FF"/><stop offset="1" stop-color="#1443C6"/></linearGradient>'
color = f'<defs>{grad}</defs><path d="M0 0h108v108H0z" fill="url(#g)"/><path d="{GROUND}" fill="#0B2684"/>'
color += "".join(f'<path d="{d}" fill="{c}"/>' for d, c in fills)
color += "".join(f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{W:.2f}" stroke-linecap="round"/>' for d, c in rings)
ring = arc(R * 0.72, 135, 405)
mono = lambda i: f'<path d="{MONO}" fill="{i}" fill-rule="evenodd"/><path d="{ring}" fill="none" stroke="{i}" stroke-width="{W * 1.15:.2f}" stroke-linecap="round"/>'

svg = lambda b: f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72">{b}</svg>'
h = "<!doctype html><meta charset=utf-8><style>body{margin:0}.r{display:flex;gap:30px;padding:20px;align-items:center}.i{overflow:hidden;flex:none}svg{display:block;width:100%;height:100%}</style>"
for bg, tone, ink in (("#dfe5ea", "#c9d7f5", "#1b3a7a"), ("#141c26", "#26354f", "#c9dcff")):
    h += f'<div class=r style="background:{bg}">'
    for s, r in ((192, 50), (192, 26), (96, 50), (48, 50), (48, 26), (24, 50)):
        h += f'<div class=i style="width:{s}px;height:{s}px;border-radius:{r}%">{svg(color)}</div>'
    for s in (96, 48, 24):
        h += f'<div class=i style="width:{s}px;height:{s}px;border-radius:50%;background:{tone}">{svg(mono(ink))}</div>'
    h += "</div>"
open(OUT, "w", encoding="utf-8").write(h)

HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<vector xmlns:android="http://schemas.android.com/apk/res/android"%s android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
fill = lambda d, c, e="": f'    <path android:pathData="{d}" android:fillColor="{c}"{e} />\n'
line = lambda d, c, w: f'    <path android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{w:.2f}" android:strokeLineCap="round" android:fillColor="#00000000" />\n'


def save(name, text):
    open(RES + name, "w", encoding="utf-8", newline="\n").write(text + "</vector>\n")


save("ic_launcher_background.xml", HEAD % ' xmlns:aapt="http://schemas.android.com/aapt"' + """    <path android:pathData="M0 0h108v108H0z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="40" android:startY="14" android:endX="68" android:endY="96" android:startColor="#FF4A86FF" android:endColor="#FF1443C6" />
        </aapt:attr>
    </path>
""" + fill(GROUND, "#FF0B2684"))
save("ic_launcher_foreground.xml", HEAD % "" + "".join(fill(d, "#FF" + c[1:]) for d, c in fills) + "".join(line(d, "#FF" + c[1:], W) for d, c in rings))
save("ic_launcher_monochrome.xml", HEAD % "" + fill(MONO, "#FF000000", ' android:fillType="evenOdd"') + line(ring, "#FF000000", W * 1.15))
