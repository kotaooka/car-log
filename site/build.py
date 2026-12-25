import re
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = ROOT / "site"
FRAMES = 18
BLUE = {"l": (0.03, 0.31, 0.8), "d": (0.0, 0.27, 0.72)}
DESIGN = [ROOT / "design/car/turn", ROOT / "design/car/care"]
DIRS = {"l": RES / "drawable-nodpi", "d": RES / "drawable-night-nodpi"}


def load(mode, name, size):
    image = Image.open(next(p for p in [d / mode / f"{name}.webp" for d in DESIGN] + [DIRS[mode] / f"{name}.webp"] if p.exists()))
    image = image.convert("RGB" if name.startswith("glow_") else "RGBA")
    w, h = image.size
    return image.resize((size, round(size * h / w)), Image.LANCZOS)


def save(image, name, quality):
    path = OUT / "img" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, "WEBP", quality=quality, alpha_quality=80, method=6)


def paint(mode, name, size):
    base = load(mode, name, size)
    glow = load(mode, "glow_" + name, size).getchannel("R")
    bands = list(base.split())
    for i, k in enumerate(BLUE[mode]):
        add = glow.point(lambda v, k=k: round(v * k))
        bands[i] = Image.frombytes("L", base.size, bytes(min(255, a + b) for a, b in zip(bands[i].tobytes(), add.tobytes())))
    return Image.merge("RGBA", bands)


def shot(mode, name, out, size, quality, glow):
    save(load(mode, name, size), f"{mode}/{out}.webp", quality)
    save(load(mode, "glow_" + name, size), f"{mode}/{out}g.webp", glow)


def cars():
    jobs = []
    for mode in DIRS:
        jobs.append(lambda mode=mode: save(paint(mode, "car_turn_00", 1100), f"{mode}/hero.webp", 82))
        for i in range(FRAMES):
            size = 900 if i == 0 else 640 if i < 7 else 560 if i < 12 else 460
            turn = round(i * 23 / (FRAMES - 1))
            jobs.append(lambda mode=mode, i=i, turn=turn, size=size: shot(mode, f"car_turn_{turn:02}", f"t{i:02}", size, 52, 40))
        for name, out, size in (("car_top", "top", 520), ("part_engine_9", "engine", 760), ("part_tire", "tire", 760), ("part_cabin", "cabin", 760), ("part_battery", "battery", 760), ("part_wiper", "wiper", 760)):
            jobs.append(lambda mode=mode, name=name, out=out, size=size: shot(mode, name, out, size, 76, 55))
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(lambda job: job(), jobs))


def fonts():
    html = "".join((OUT / f).read_text(encoding="utf-8") for f in ("index.html", "main.js") if (OUT / f).exists())
    text = "".join(sorted(set(re.sub(r"\s", "", html)) | set(map(chr, range(32, 127)))))
    for source, out, chars in (("mplus1p_medium", "mplus1p-500", text), ("mplus1p_bold", "mplus1p-700", text), ("overpass", "overpass", "".join(map(chr, range(32, 127))))):
        font = TTFont(RES / f"font/{source}.ttf")
        if "fvar" in font:
            font = instancer.instantiateVariableFont(font, {"wght": 650})
        options = subset.Options(flavor="woff2", layout_features=["*"], name_IDs=["*"])
        maker = subset.Subsetter(options)
        maker.populate(text=chars)
        maker.subset(font)
        font.flavor = "woff2"
        font.save(OUT / f"fonts/{out}.woff2")


if __name__ == "__main__":
    cars()
    fonts()
    for p in ("img/l", "img/d", "fonts"):
        files = list((OUT / p).iterdir())
        print(p, len(files), sum(f.stat().st_size for f in files) // 1024, "KiB")
