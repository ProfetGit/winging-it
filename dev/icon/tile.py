"""The promo tile other pages show for this mod: release-art/promo-tile/promo-tile-60fps.webp."""
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
KIT = MOD.parents[1] / "tools/Description-Kit/dev"
sys.path.insert(0, str(KIT))
import make_promo as mp  # noqa: E402
import webp60  # noqa: E402

KEY = "winging_it"
ICON = MOD / "release-art/icon/icon-animated-60fps.webp"
OUT = MOD / "release-art/promo-tile/promo-tile-60fps.webp"

mp.M.PACKS.setdefault(KEY, dict(mp.M.PACKS["homely"], plate="#4C9ADA", ink="#1A1A36", motif="cloud",
                                motif_cols=("#A9D6F5", "#7FBDEB")))
tile = dict(icon=str(ICON.relative_to(mp.WS)), chip="clientserver", name=mp.lines("WingingIt", "banner_title"),
            tag=mp.spr("WingingIt", "banner_tagline"))
base = mp.compose_static(KEY, tile)[0].convert("RGBA")
icon = Image.open(ICON)
frames = []
for i in range(icon.n_frames):
    icon.seek(i)
    f = base.copy()
    f.alpha_composite(icon.convert("RGBA"), (mp.icon_x(icon.width), (mp.TH * mp.S - icon.height) // 2))
    frames.append(f)
OUT.parent.mkdir(parents=True, exist_ok=True)
frames[0].save(OUT, save_all=True, append_images=frames[1:], duration=webp60.webp_durations(ICON), loop=0,
               lossless=True, quality=100, method=6, exact=True)
frames[len(frames) // 2].save("/tmp/wi_tile.png")
print(OUT, len(frames), OUT.stat().st_size // 1024, "KiB")
