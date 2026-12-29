"""The wind in the cloth: close on him and the wing from the front, a round that closes."""
from fly import *  # noqa: F403

N = 180
begin()
dark(.5)
S.sun(-128, 40, 3.0, (1, .84, .62), 3)
cruise(N, 11, (-2.1, -6.6, -.75), (0, 0, -.10), 31, bank=8, head=lambda t: (0, 10 * math.sin(2 * math.pi * t)))
lamps(N, key=2.5, rim=4.2, side=1, low=10)
render(N)
