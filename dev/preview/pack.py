#!/usr/bin/env python3
"""From rendered and recorded frames to the films the settings screen plays.

  pack.py films [name ...]                     packs films into the mod's assets (all of FILMS without a name)
  pack.py sheet <dir of frames> <out.png>      rendered frames on the box's dark, as one sheet
"""
import glob
import json
import subprocess
import sys
import warnings
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

W, H = 592, 448                                                    # the box (198 x 150) at three times its size, in whole 16 px squares
BASE, WARM = np.array((24, 25, 27.)), np.array((255, 191, 150.))    # the box's dark and the pool of light on it


def backdrop(w=W, h=H):
    x, y = np.meshgrid((np.arange(w) + .5) / w * 2 - 1, (np.arange(h) + .5) / h * 2 - 1)
    r = np.clip(1 - np.hypot(x, y), 0, 1)
    pool = (r * r * (3 - 2 * r) * .105)[..., None]
    return BASE * (1 - pool) + WARM * pool


def edge(w=W, h=H, left=.13, right=.13, bottom=.24):
    """things come out of the dark at the sides and below, never cut off by the frame"""
    x, y = (np.arange(w) + .5) / w, (np.arange(h) + .5) / h
    s = lambda v: np.clip(v, 0, 1) ** 2 * (3 - 2 * np.clip(v, 0, 1))
    return (s(x / left) * s((1 - x) / right))[None] * s((1 - y) / bottom)[:, None]


def on_dark(path, fade=True):
    im = np.asarray(Image.open(path).convert("RGBA"), float)
    a = im[..., 3:] / 255
    if fade:
        a = a * edge(im.shape[1], im.shape[0])[..., None]
    return im[..., :3] * a + backdrop(im.shape[1], im.shape[0]) * (1 - a)


def sheet(folder, out, cols=4):
    m = [on_dark(f) for f in sorted(glob.glob(folder + "/f_*.png"))]
    h, w = m[0].shape[:2]
    s = Image.new("RGB", (cols * w, -(-len(m) // cols) * h))
    for i, x in enumerate(m):
        s.paste(Image.fromarray(x.round().astype(np.uint8)), (i % cols * w, i // cols * h))
    s.resize((s.width * 2 // 3, s.height * 2 // 3), Image.LANCZOS).save(out)


HERE = Path(__file__).resolve().parent
MOD, SHOWCASE = HERE.parents[1], HERE.parents[3] / "media/Showcase/out"
OUT = MOD / "src/main/resources/assets/wingingit/film"
FPS, BLEND = 60, 16


def loops(m, blend=BLEND):
    """the last pictures melt into the ones just before the first: m starts with those"""
    m = m.astype(np.float32)
    k = ((np.arange(blend) + 1) / (blend + 1))[:, None, None, None]
    k = k * k * (3 - 2 * k)
    m[-blend:] = m[-blend:] * (1 - k) + m[:blend] * k
    return m[blend:]


def slides(m, blend=18, gap=8):
    """the next round pushes the last one out to the left, a strip of the box's dark between them"""
    m = m.copy()
    n, h, w = m.shape[:3]
    dark = np.broadcast_to(BASE.astype(np.uint8), (h, gap, 3))
    for i in range(blend):
        k = (i + 1) / (blend + 1)
        at = round((w + gap) * k * k * (3 - 2 * k))
        m[n - blend + i] = np.concatenate([m[n - blend + i], dark, m[i]], axis=1)[:, at:at + w]
    return m[blend:]


def cuts(m):
    """straight on: the camera is just slipping back into his head, and the next picture is out of his eyes anyway"""
    return m


def rendered(name):
    """a Blender film on the box's dark; fixed fine grain keeps the soft light from showing steps"""
    grain = np.random.default_rng(4).uniform(-.5, .5, (H, W, 1))
    files = sorted((MOD / "dev/.work/preview" / name).glob("f_*.png"))
    return np.stack([np.clip(on_dark(f) + grain, 0, 255).round().astype(np.uint8) for f in files])


def recorded(name, start, end, w=W, h=H, seam=loops, lead=BLEND):
    """pictures start..end of a take, at half its size; lead more before the start for the loop's seam"""
    first = start - lead
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(SHOWCASE / name / f"{name}.mp4"), "-vf",
                          f"trim=start_frame={first}:end_frame={end},setpts=PTS-STARTPTS,scale={w}:{h}:flags=area:in_color_matrix=bt709",
                          "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], capture_output=True, check=True).stdout
    m = np.frombuffer(raw, np.uint8).reshape(-1, h, w, 3)
    assert len(m) == end - first, (name, len(m))
    return seam(m)


def track(name, column, start, end):
    """one number per picture out of the recorder's notes"""
    rows = [r.split("\t") for r in (SHOWCASE / name / f"{name}.poses.tsv").read_text().splitlines() if r[:1].isdigit()]
    return [float(r[column]) for r in rows[start:end]]


def through_seam(v, lead):
    """numbers that go with pictures joined by slides(): v starts with the lead"""
    v = list(v)
    n = len(v)
    for i in range(lead):
        k = (i + 1) / (lead + 1)
        k = k * k * (3 - 2 * k)
        v[n - lead + i] = v[n - lead + i] * (1 - k) + v[i] * k
    return [round(x, 3) for x in v[lead:]]


def leans(name, start, end):
    """degrees the wing banks at each picture: the turn out of the recorder's notes through the view's own spring (FlightView.lean)"""
    x, z, yaw = (np.array(track(name, c, 0, end + 1)) for c in (1, 3, 4))
    yaw = np.unwrap(np.radians(yaw))
    speed, turn = np.hypot(np.diff(x), np.diff(z)) * FPS, np.diff(yaw) * FPS
    want = np.degrees(np.arctan(turn * speed / 22))
    out, v, at, rate, damp = [], 0., want[start // 2], 7.5, .9
    for w in want:
        for _ in range(4):
            v += (rate * rate * (w - at) - 2 * damp * rate * v) / FPS / 4
            at += v / FPS / 4
        out.append(at)
    return out[start:end]


STRIP, ROOM = 160, 48


def warp(m, p, h, w, ox=0, oy=0):
    """m looked at through p = (a, b, tx, c, d, ty): the point x, y of the result comes from (1+a)x+by+tx, cx+(1+d)y+ty. NaN outside."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    x, y = x - ox - W / 2, y - oy
    u, v = x + p[0] * x + p[1] * y + p[2] + W / 2, y + p[3] * x + p[4] * y + p[5]
    i, j = np.floor(u).astype(int), np.floor(v).astype(int)
    ok = (i >= 0) & (j >= 0) & (i < m.shape[1] - 1) & (j < m.shape[0] - 1)
    i, j = np.clip(i, 0, m.shape[1] - 2), np.clip(j, 0, m.shape[0] - 2)
    fx, fy = (u - i)[..., None], (v - j)[..., None]
    out = (m[j, i] * (1 - fx) + m[j, i + 1] * fx) * (1 - fy) + (m[j + 1, i] * (1 - fx) + m[j + 1, i + 1] * fx) * fy
    out[~ok] = np.nan
    return out


def follow(m, ref, p, use):
    """how the wing of picture m lies against the one of ref (Lucas-Kanade, turned, moved and scaled evenly)"""
    p = np.array(p, float)
    y, x = np.mgrid[0:STRIP, 0:W].astype(np.float32)
    x = x - W / 2
    for _ in range(25):
        now = warp(m, p, STRIP, W)
        gy, gx = np.gradient(now.mean(-1))
        e = (now - ref).mean(-1)
        ok = use & np.isfinite(e) & np.isfinite(gx) & np.isfinite(gy)
        k = 1 / (1 + (e[ok] / 12) ** 2)
        J = np.stack([gx * x + gy * y, gx * y - gy * x, gx, gy], -1)[ok]       # scale, turn, along, down
        q = -np.linalg.solve((J * k[:, None]).T @ J + np.eye(4) * 1e-3, (J * k[:, None]).T @ e[ok])
        p += (q[0], q[1], q[2], -q[1], q[0], q[3])
        if abs(q[2]) + abs(q[3]) + 300 * (abs(q[0]) + abs(q[1])) < .01:
            break
    return p, float(np.abs(e[ok]).mean())


# the lower edge of the wing in the still pictures wing() makes, traced by hand
EDGES = {
    "leanwing": [(0, 10), (40, 30), (50, 36), (55, 38), (70, 55), (81, 58), (93, 75), (104, 77), (120, 79), (160, 81), (168, 96), (177, 99), (195, 99),
                 (197, 97), (213, 97), (215, 99), (238, 99), (241, 104), (320, 104), (352, 104), (380, 105), (400, 107), (430, 110), (457, 113),
                 (462, 111), (463, 107), (484, 109), (489, 107), (502, 109), (504, 111), (523, 113), (532, 111), (540, 98), (580, 99), (600, 101),
                 (607, 101), (621, 84), (632, 82), (646, 62), (650, 50), (652, 38), (688, 20)],
    "wingwing": [(0, 30), (30, 55), (48, 75), (60, 89), (72, 89), (87, 107), (153, 106), (161, 119), (168, 120), (172, 125), (189, 125), (192, 118),
                 (207, 118), (209, 120), (231, 118), (235, 122), (250, 122), (282, 120), (310, 118), (378, 118), (400, 120), (450, 122), (455, 120),
                 (456, 116), (477, 118), (479, 116), (495, 118), (498, 123), (516, 123), (519, 118), (525, 117), (533, 103), (590, 103), (601, 101),
                 (615, 84), (625, 83), (638, 69), (640, 66), (660, 40), (688, 10)],
}


def wing(name, take, start, end, lead=18):
    """the wing in your own view, cut out of a take: held still, it is what stays the same while the country goes by. One picture,
    and for each picture of the film where it lies: turned (radians), moved along and down (pixels), size. The last `lead` are of
    the round that slides in."""
    raw = recorded(take, start - lead, end, W, H, seam=cuts, lead=0)[:, :STRIP].astype(np.float32)
    mid = len(raw) // 2
    use = np.zeros((STRIP, W), bool)
    use[2:46, 70:-70] = True
    P = [None] * len(raw)
    P[mid] = np.zeros(6)
    worst = 0
    for order in (range(mid + 1, len(raw)), range(mid - 1, -1, -1)):
        p = P[mid]
        for i in order:
            p, e = follow(raw[i], raw[mid], p, use)
            P[i], worst = p, max(worst, e)
    room = (STRIP + ROOM, W + 2 * ROOM)
    held = np.stack([warp(raw[i], P[i], *room, ROOM, ROOM) for i in range(0, len(raw), 3)])
    with warnings.catch_warnings():
        warnings.simplefilter("ignore")
        still = np.nanmedian(held, 0)
    print(name, "worst fit", round(worst, 2), "turn", np.degrees([min(p[1] for p in P), max(p[1] for p in P)]).round(2))
    h, w = still.shape[:2]
    # what no picture showed, past the edges of the view, goes on as its nearest neighbour
    for x in range(w):
        have = np.flatnonzero(np.isfinite(still[:, x, 0]))
        if len(have):
            top = min(have[0] + 2, have[-1])
            still[:top, x] = still[top, x]
            still[have[-1]:, x] = still[have[-1], x]
    left, right = ROOM + 12, w - ROOM - 12                              # seen in most pictures up to here
    still[:36, :left] = still[:36, left:left + 1]
    still[:36, right:] = still[:36, right - 1:right]
    still[~np.isfinite(still)] = 0
    big = Image.new("L", (w * 8, h * 8))
    ImageDraw.Draw(big).polygon([(0, 0)] + [(x * 8, (y - .6) * 8) for x, y in EDGES[name]] + [(w * 8, 0)], fill=255)
    solid = np.asarray(big.resize((w, h), Image.BOX), float)
    # the sky never shines through at the rim: colours come from two pixels further in
    inside = solid > 254
    for _ in range(2):
        inside[1:] &= inside[:-1].copy()
        inside[:-1] &= inside[1:].copy()
        inside[:, 1:] &= inside[:, :-1].copy()
        inside[:, :-1] &= inside[:, 1:].copy()
    for _ in range(6):
        near, n = np.zeros_like(still), np.zeros((h, w, 1))
        for ax, by in ((0, 1), (0, -1), (1, 1), (1, -1)):
            m = np.roll(inside, by, ax)[..., None]
            near += np.where(m, np.roll(still, by, ax), 0)
            n += m
        grow = ~inside & (n[..., 0] > 0)
        still[grow] = (near / np.maximum(n, 1))[grow]
        inside |= grow
    Image.fromarray(np.concatenate([still, solid[..., None]], -1).round().clip(0, 255).astype(np.uint8)).save(OUT / f"{name}.png", optimize=True)
    P = np.array(P[lead:] + P[:lead])
    notes = dict(turn=-P[:, 1], along=P[:, 2], down=P[:, 5], size=1 + P[:, 0])
    (OUT / f"{name}.json").write_text(json.dumps({k: v.round(4).tolist() for k, v in notes.items()}, separators=(",", ":")) + "\n")


def encode(name, m, crf, **notes):
    """what the mod's own reader understands (client/settings/H264.java); check.sh compares it with ffmpeg"""
    n, h, w = m.shape[:3]
    OUT.mkdir(parents=True, exist_ok=True)
    out = OUT / f"{name}.h264"
    p = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{w}x{h}", "-r", str(FPS), "-i", "-",
                          "-vf", "scale=out_color_matrix=bt709:out_range=full:flags=accurate_rnd+full_chroma_int", "-pix_fmt", "yuvj420p",
                          "-c:v", "libx264", "-profile:v", "baseline", "-preset", "veryslow", "-crf", str(crf), "-bf", "0", "-g", "99999",
                          "-x264-params", "keyint=infinite:scenecut=0:slices=1:sliced-threads=0:weightp=0:aq-mode=3", "-f", "h264", str(out)],
                         stdin=subprocess.PIPE)
    for f in m:
        p.stdin.write(np.clip(f, 0, 255).round().astype(np.uint8).tobytes())
    p.stdin.close()
    assert p.wait() == 0
    if notes:
        (OUT / f"{name}.json").write_text(json.dumps(notes, separators=(",", ":")) + "\n")
    print(f"{name}: {n} pictures, {out.stat().st_size / 1024:.0f} kB")


FILMS = {
    "hint": lambda: encode("hint", rendered("hint"), 22),
    "chase": lambda: encode("chase", recorded("wip_chase", 40, 294, seam=cuts, lead=0), 25),
    "eyes": lambda: encode("eyes", recorded("wip_eyes", 40, 342, seam=slides, lead=18), 25),
    "card": lambda: encode("card", rendered("card"), 22),
    "sound": lambda: encode("sound", rendered("sound"), 22),
    "wear": lambda: encode("wear", rendered("wear"), 22),
    # the same flight twice: the second time round the cloth is worn out
    "worn": lambda: encode("worn", np.concatenate([rendered("wear"), rendered("worn")]), 22),
    "speed0": lambda: encode("speed0", rendered("speed0"), 22),
    "speed1": lambda: encode("speed1", rendered("speed1"), 22),
    "speed2": lambda: encode("speed2", rendered("speed2"), 22),
    "widen": lambda: encode("widen", recorded("wip_widen", 75, 375, seam=slides, lead=18), 25,
                            fov=through_seam(track("wip_widen", 6, 57, 375), 18)),
    # room around the picture for turning it: the middle W x H is what you see
    "lean": lambda: encode("lean", recorded("wip_lean", 78, 438, 688, 576, seam=slides, lead=18), 26,
                           bank=through_seam(leans("wip_lean", 60, 438), 18)),
    "leanwing": lambda: wing("leanwing", "wip_lean1", 78, 438),
    "wing": lambda: encode("wing", recorded("wip_wing", 78, 378, seam=slides, lead=18), 26),
    "wingwing": lambda: wing("wingwing", "wip_wing1", 78, 378),
}


def films(*names):
    for n in names or FILMS:
        FILMS[n]()


if __name__ == "__main__":
    globals()[sys.argv[1]](*sys.argv[2:])
