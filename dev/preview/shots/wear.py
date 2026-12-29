"""The glider from behind and above, so the cloth shows; torn=1 the same flight with the worn-out cloth."""
from fly import *  # noqa: F403

N = 240
begin()
dark(.5)
S.sun(-40, 48, 3.0, (1, .84, .62), 3)
cruise(N, 10, (-3.0, 4.6, 3.5), (0, .1, -.12), 33, bank=6, torn=bool(int(A.get("torn", 0))))
lamps(N, key=2.0, rim=3.4, side=1, low=24)
render(N)
