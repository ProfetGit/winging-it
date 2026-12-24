package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.profetgit.wingingit.wind.Lift;
import io.github.profetgit.wingingit.wind.Wind;
import org.junit.jupiter.api.Test;

class WindTest {
    private static final Lift.Tuning T = new Lift.Tuning();
    private static final Wind.Now EAST = new Wind.Now(1, 0, 6);

    @Test
    void turnsSlowlyAndStaysInRange() {
        for (long seed = 0; seed < 40; seed++)
            for (double t = 0; t < 400_000; t += 1_000) {
                Wind.Now a = Wind.at(seed, t), b = Wind.at(seed, t + 12_000);
                double turned = Math.toDegrees(Math.acos(Math.min(1, a.x() * b.x() + a.z() * b.z())));
                assertTrue(turned <= 90, "turned " + turned);
                assertTrue(a.strength() >= Wind.MIN - 1e-9 && a.strength() <= Wind.MAX + 1e-9, "strength " + a.strength());
                assertEquals(1, Math.hypot(a.x(), a.z()), 1e-9);
            }
    }

    @Test
    void seedsDiffer() {
        assertTrue(Math.abs(Wind.at(1, 0).x() - Wind.at(2, 0).x()) > 1e-3);
    }

    /** A 50-block step, the wind blowing at it. */
    private static double cliff(double x, double z) {
        return 64 + 50 * Math.clamp((x + 2) / 4, 0, 1);
    }

    @Test
    void ridgeLiftsInFrontSinksBehindAndEndsAboveTheCrest() {
        double front = Lift.ridge(T, WindTest::cliff, EAST, -8, 100, 0);
        assertTrue(front > 2.5 && front <= 4, "front " + front);
        assertTrue(Lift.ridge(T, WindTest::cliff, new Wind.Now(-1, 0, 6), -8, 100, 0) < 0, "lee");
        assertTrue(Lift.ridge(T, WindTest::cliff, new Wind.Now(-1, 0, 9), -8, 100, 0) >= -1, "never sinks more than 1");
        assertEquals(0, Lift.ridge(T, WindTest::cliff, EAST, -8, 114 + 24, 0), 1e-9);
        assertTrue(Lift.ridge(T, WindTest::cliff, EAST, -8, 114 + 12, 0) > 1.25, "still climbs 12 over the crest");
        assertEquals(0, Lift.ridge(T, WindTest::cliff, EAST, -60, 80, 0), 1e-9);
        assertEquals(0, Lift.ridge(T, (x, z) -> 70, EAST, 0, 80, 0), 1e-9);
    }

    @Test
    void aCliffAcrossTheWindGivesNothing() {
        assertEquals(0, Lift.ridge(T, WindTest::cliff, new Wind.Now(0, 1, 9), -8, 100, 0), 1e-9);
    }

    @Test
    void groundNotLoadedIsFlat() {
        assertEquals(0, Lift.ridge(T, (x, z) -> Double.NaN, EAST, 0, 80, 0), 1e-9);
        assertEquals(0, Lift.ridge(T, (x, z) -> Math.abs(x) < 5 ? 70 : Double.NaN, EAST, 0, 80, 0), 1e-9);
    }

    @Test
    void campfireColumn() {
        assertEquals(T.fire, Lift.fire(T, false, 0, 64, 0, 0, 66, 0), 1e-9);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 0, 76.5, 0), 1e-9);
        assertTrue(Lift.fire(T, true, 0, 64, 0, 0, 84, 0) > 3);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 7.5, 66, 0), 1e-9);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 0, 62, 0), 1e-9);
    }

    @Test
    void strongestCounts() {
        assertEquals(4, Lift.strongest(4, 2));
        assertEquals(2, Lift.strongest(-1, 2));
        assertEquals(-1, Lift.strongest(-1, 0));
    }
}
