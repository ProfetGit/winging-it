"""Low over a row of blocks, seen from the side: v=8, 10 or 13 blocks a second, 24 blocks a round."""
from fly import *  # noqa: F403

V = float(A.get("v", 10))
N = round(24 / V * FPS)
begin()
dark(.5)
eye = np.array((-7.4, -1.9, -.3))
S.sun(-128, 40, 3.0, (1, .84, .62), 3)
G = "grass_block[snowy=false]"
row = {}
for z, tall in ((0, 1), (1, 1), (2, 2), (5, 1), (6, 1), (9, 2), (10, 1)):
    for y in range(-4, -4 + tall + 2):
        row[(0, y, z)] = "dirt"
    row[(0, -4 + tall + 2, z)] = G
row |= {(0, 0, 1): "poppy", (0, 0, 5): "short_grass", (0, 0, 6): "dandelion", (0, 0, 10): "oxeye_daisy"}
piece(row, [eye], "row", [(0, 12 * k, 0) for k in range(-5, 3)])
cruise(N, V, eye, (0, -.35, -1.02), 38, bob=.06, bank=3, base=3.9, step=24)
lamps(N, key=2.5, rim=4.2, side=1, low=10)
render(N)
