"""Shared by the shots that only fly: he goes to -Y at a steady speed, the lens keeps up with him, the round closes."""
from scene import *  # noqa: F403
from flyer import Flyer, glide


def cruise(n, speed, eye, look, fov, bob=.10, bank=6, torn=False, turns=1, head=(0, 0), base=2.0, step=None):
    """n pictures; bank: how far he rocks from side to side, degrees; head(t 0..1) -> down, left"""
    t = np.arange(n) / n
    step = np.array((0, -speed * n / FPS, 0)) if step is None else np.array((0, -step, 0))
    P = np.stack([0 * t, t * step[1], base + bob * np.sin(2 * np.pi * turns * t)], 1)
    shown = glide(P, np.ones(n), loop=step, bank=bank * np.sin(2 * np.pi * turns * t + .7), heading=np.zeros(n))
    cam = S.camera(np.array(eye) + P[0], np.array(look) + P[0], lens(fov))
    him = Flyer(torn=torn)
    blink = F.blinks(n, 5, .5, (1.1, 1.9))
    for i in range(n):
        at = np.array((0, P[i][1], base + (P[i][2] - base) * .35))
        F.key_cam(cam, i + 1, at + eye, at + look)
        h = head(t[i]) if callable(head) else head
        him.fly(i + 1, P[i], shown[i], h, dict(blink=blink[i], brow=.3))
    return him, P, step
