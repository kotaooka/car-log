import re
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = ROOT / "site"
PARTS = ("oil", "cabinfilter", "battery", "wiper", "pressure")


def save(source, name, size, quality):
    image = Image.open(source)
    path = OUT / "img" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    image.resize((size, round(size * image.height / image.width)), Image.LANCZOS).save(path, "WEBP", quality=quality, alpha_quality=85, method=6)


def pictures():
    save(ROOT / "design/my-car/sample.webp", "photo.webp", 1100, 82)
    for name in PARTS:
        save(RES / f"drawable-nodpi/part_{name}.webp", f"part/{name}.webp", 640, 80)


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
    pictures()
    fonts()
    for p in ("img", "img/part", "fonts"):
        files = [f for f in (OUT / p).iterdir() if f.is_file()]
        print(p, len(files), sum(f.stat().st_size for f in files) // 1024, "KiB")
