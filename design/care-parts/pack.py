import sys
from pathlib import Path
import numpy as np
from PIL import Image
SOURCE, SIZE = Path(sys.argv[1]), 720
OUT = Path(__file__).resolve().parents[2] / "app/src/main/res/drawable-nodpi"
axis = (np.arange(SIZE) + 0.5) / SIZE * 2 - 1
far = np.hypot(*np.meshgrid(axis, axis))
fade = np.clip((1 - far) / 0.16, 0, 1)
for name in "tire pressure brake brakefluid battery wiper washer cabinfilter airfilter oilfilter oil coolant plug belt tool".split():
    image = np.asarray(Image.open(SOURCE / f"{name}.png").convert("RGBA").resize((SIZE, SIZE), Image.LANCZOS)).copy()
    image[..., 3] = np.round(image[..., 3] * fade)
    Image.fromarray(image).save(OUT / f"part_{name}.webp", "WEBP", quality=86, alpha_quality=90, method=6)
