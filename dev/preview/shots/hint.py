"""Opening hint: he runs to the edge, looks down, hops off, presses jump, the glider opens and carries him to the next
ledge, where it starts again. He goes to -Y; the ledge ends at y = 0 and its top is at z = 0."""
from scene import *  # noqa: F403
import rig
from flyer import BAR, HANDS, PX, Flyer, glide, mix, pose, smooth, hang

T, N = 5.0, 300
HOP, OPEN, DOWN = 1.42, 1.78, 4.42                                     # leaves the edge, presses jump again, feet on the next ledge
UP, OUT, G = 6.0, 3.6, 23.0
STEP = np.array((0.0, -17.0, -2.0))                                    # from ledge to ledge
LAND = 3.55                                                            # how far before the edge he comes down
FAST = 4.6                                                             # running

t = np.arange(N) / FPS
hop, press, down = (int(round(s * FPS)) for s in (HOP, OPEN, DOWN))


def ground(s):
    """where he is on a ledge, blocks before the edge; s: seconds from the loop's start, below 0 = still running in"""
    a = LAND - FAST * (T - DOWN)
    return F.pchip([(DOWN - T, LAND), (0, a), (.28, .52), (.46, .30), (.66, .34), (1.22, .40), (HOP, .10)], s)


feet = np.zeros((N, 3))
for i, s in enumerate(t):
    if i < hop:
        feet[i] = 0, ground(s), 0
    elif i < press:
        d = s - HOP
        feet[i] = 0, ground(HOP) - OUT * d, UP * d - G * d * d / 2
    elif i >= down:
        feet[i] = STEP + (0, ground(s - T), 0)
# --- the flight: the fall runs out into a swoop, a long glide, the nose comes up and he settles on his feet
A, B = feet[press - 1] + (feet[press - 1] - feet[press - 2]), STEP + (0, LAND, 0)
v0 = np.array((0, -OUT, UP - G * (OPEN - HOP)))
span = DOWN - OPEN
z = [(0, A[2]), (.24, A[2] - .62), (.5, A[2] - .50), (.95, A[2] + .10), (1.45, A[2] + .02), (1.95, B[2] + .95), (2.3, B[2] + .42), (span, B[2])]
y = np.cumsum([0] + [F.pchip([(0, OUT), (.4, 4.6), (.9, 6.6), (1.7, 6.9), (2.2, 5.6), (span, FAST)], (k + .5) / FPS) for k in range(down - press)])
y *= (A[1] - B[1]) / y[-1]
print("SHOT flight speed", round(float(np.diff(y).max() * FPS), 1), flush=True)
for i in range(press, down):
    k = (i - press) / FPS
    feet[i] = 0, A[1] - y[i - press], F.pchip(z, k)
way = feet + (0, 0, BAR * PX)
FOLD = [(0, 1), (.15, .42), (.56, 0)]                                 # the cloth goes at once, the arms come down after it
op = np.array([0 if i < press else min(1, (t[i] - OPEN) / .5) if i < down else max(0, F.pchip(FOLD, t[i] - DOWN)) for i in range(N)])
flare = np.array([F.ease(s, DOWN - .5, DOWN - .16) if s < DOWN else 1 - F.ease(s, DOWN, DOWN + .1) for s in t])
shown = glide(way, op, flare=flare)

begin()
dark(.5)
eye = np.array((-5.3, -5.0, 1.49))
look = np.array((0, -.95, 1.30))
cam = S.camera(eye, look, lens(37))
S.sun(-128, 40, 3.0, (1, .84, .62), 3)
GRASS = "grass_block[snowy=false]"
piece({**{(x, y_, z_): GRASS if y_ == -1 else "dirt" for x in (-1, 0) for z_ in range(-6, 0) for y_ in (-4, -3, -2, -1)},
       (0, 0, -2): "poppy", (0, 0, -5): "short_grass", (0, 0, -4): "dandelion"}, [eye], "ledge", [k * STEP for k in (-1, 0, 1, 2)])
him = Flyer()
hero = him.hero
blink = F.blinks(N, 3, .5, (1.1, 1.9))

# --- the lens goes along with him, softly, and is a ledge further after a round
drift = t[:, None] / T * STEP
mid = calm(feet * (1, 1, .85) - drift, .16) + drift
bpy.context.scene.frame_set(1)
for i, s in enumerate(t):
    f = i + 1
    F.key_cam(cam, f, mid[i] + eye + (0, .55, 0), mid[i] + look + (0, .55, 0))
    face = dict(blink=blink[i], brow=F.pchip([(0, .2), (.32, .3), (.46, 1.1), (.9, .8), (1.2, .2), (OPEN, .9), (2.6, .5), (T, .2)], s),
                lookz=F.pchip([(0, 0), (.4, 0), (.52, -.8), (.98, -.8), (1.1, 0), (T, 0)], s))
    root = F.root_at(Vector(feet[i]), 0)
    run = lambda q: hero.ground(rig.gait("run", (LAND - ground(q)) / 2.9 + .55), root)
    if i < hop:
        # one soft wave of the arms to keep his balance, the left one a little ahead
        wave = lambda q: F.pchip([(.26, 0), (.50, 1), (.72, .45), (.92, .62), (1.24, 0)], q) if .26 < q < 1.24 else 0
        fl, fr = wave(s + .05), wave(s)
        edge = dict(lean=F.pchip([(0, 0), (.26, -4), (.42, 15), (.58, -7), (.74, 6), (1.1, 5), (1.34, 15), (HOP, 6)], s),
                    head=F.pchip([(0, 0), (.4, 2), (.6, 36), (.98, 38), (1.16, 0), (HOP, -8)], s),
                    arm_l=10 + 22 * fl, armroll_l=-10 - 50 * fl, arm_r=34 - 20 * fr, armroll_r=6 + 32 * fr)
        edge = hero.plant(edge, {"r": (-2, -1.4), "l": (2, 1.4)}, root, F.pchip([(0, 0), (1.18, 0), (1.33, 3.2), (HOP, .4)], s))
        left = mix(hero, run(s), edge, F.ease(s, .16, .38))
        him.walk(f, {**left, **face}, root)
        continue
    d = s - HOP
    air = {**mix(hero, left, dict(thigh_r=38, thigh_l=-24, arm_l=105, armroll_l=-34, arm_r=94, armroll_r=24, lean=6, head=8), F.ease(d, -.02, .30)), **face}
    if i < press:
        him.walk(f, air, root)
    elif op[i] <= 0:
        him.walk(f, {**run(s - T), **face}, root)
    else:
        head = F.pchip([(0, 6), (OPEN + .4, 4), (OPEN + .9, -10), (DOWN - .9, -4), (DOWN - .3, 24), (DOWN, 10), (T, 0)], s), F.pchip([(0, 0), (OPEN + .5, 0), (OPEN + .85, -26), (OPEN + 1.5, -26), (OPEN + 1.8, 0)], s)
        land = F.ease(s, DOWN - .28, DOWN + .06)
        him.fly(f, way[i], shown[i], head, face, mix(hero, air, run(s - T), land), upright=land)
lamps(N, key=2.5, rim=4.2, side=1, at=.5, low=10)
render(N)
