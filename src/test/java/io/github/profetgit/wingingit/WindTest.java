package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.flight.GlideWatch;
import io.github.profetgit.wingingit.wind.Lift;
import io.github.profetgit.wingingit.wind.Thermals;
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
        assertTrue(front > T.ridge * 0.6 && front <= T.ridge, "front " + front);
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

    @Test
    void gustsAreTheSameForEveryoneShortAndSmooth() {
        for (long seed = 0; seed < 8; seed++) {
            double was = 0;
            int started = 0, lasted = 0, high = 0;
            for (long t = 0; t < 40_000; t++) {
                double g = Wind.gust(seed, t);
                assertEquals(g, Wind.gust(seed, t), 0);
                assertTrue(g >= 0 && g <= 1 && Math.abs(g - was) <= 0.1, "from " + was + " to " + g);
                if (g > 0 && was == 0) started++;
                lasted = g > 0 ? lasted + 1 : 0;
                assertTrue(lasted <= 80, "a gust of " + lasted + " ticks");
                if (g == 0 && was > 0) high++;
                was = g;
            }
            assertTrue(started > 150 && started < 250, "gusts " + started);
        }
        assertTrue(java.util.stream.LongStream.range(0, 4_000).anyMatch(t -> Wind.gust(1, t) != Wind.gust(2, t)));
    }

    @Test
    void weatherBlowsHarder() {
        assertEquals(1, Wind.weather(0, 0, 0), 1e-9);
        assertEquals(1.3, Wind.weather(1, 0, 0), 1e-9);
        assertEquals(1.6, Wind.weather(1, 1, 0), 1e-9);
        assertTrue(Wind.weather(1, 1, 1) > 1.9);
        assertEquals(Wind.END, Wind.end(5).strength());
        assertEquals(1, Math.hypot(Wind.end(5).x(), Wind.end(5).z()), 1e-9);
    }

    /** A thunder wind at its hardest, a pilot swinging from against it to with it: the server must not call that cheating. */
    @Test
    void gustDriftIsNoCheating() {
        GlidePhysics f = new GlidePhysics(0, 0, -10, 180);
        GlideWatch watch = new GlideWatch();
        GlidePhysics.Tuning tuning = new GlidePhysics.Tuning();
        double x = 0, y = 500, z = 0, drift = Wind.MAX * Wind.weather(1, 1, 1) * 0.25;
        for (int i = 0; i < 2400; i++) {
            double yaw = (i / 300) % 2 == 0 ? 180 : 0, pitch = (i / 450) % 2 == 0 ? 0 : 30;
            f.step(tuning, new GlidePhysics.Input(pitch, yaw, 0, 0, false), new GlidePhysics.Air(0, 0, drift));
            x += f.vx * GlidePhysics.DT;
            y += f.vy * GlidePhysics.DT;
            z += f.vz * GlidePhysics.DT;
            assertTrue(!watch.impossible(x, y, z, 0), "folded at tick " + i);
        }
    }

    /** Flat ground 64 high, warm or not. */
    private static Thermals.Surface flat(boolean warm) {
        return (x, z) -> new Thermals.Sample(64, warm);
    }

    @Test
    void warmAirStandsStillThenMoves() {
        Thermals.Spot a = Thermals.spot(7, 3, -2, 100_000);
        assertEquals(a, Thermals.spot(7, 3, -2, a.to() - 1));
        assertEquals(Thermals.PERIOD, a.to() - a.from());
        assertTrue(!a.equals(Thermals.spot(7, 3, -2, a.to())));
        assertTrue(a.x() > 3 * 96 && a.x() < 4 * 96 && a.z() > -2 * 96 && a.z() < -96);
        for (long seed = 0; seed < 200; seed++) {
            double r = Thermals.spot(seed, 0, 0, 0).radius();
            assertTrue(r >= 6 && r <= 9, "radius " + r);
        }
        Thermals.Column c = Thermals.read(a, flat(true)).column();
        assertEquals(0, c.life(c.from()), 1e-9);
        assertEquals(0.5, c.life(c.from() + 200), 1e-9);
        assertEquals(1, c.life(c.from() + 4000), 1e-9);
        assertEquals(0, c.life(c.to()), 1e-9);
    }

    @Test
    void warmAirOnlyOverWarmLoadedGround() {
        Thermals.Spot s = Thermals.spot(7, 0, 0, 0);
        assertTrue(Thermals.read(s, flat(false)).column() == null);
        assertTrue(Thermals.read(s, (x, z) -> new Thermals.Sample(64, x < s.x() - 1)).column() == null, "a third warm");
        assertTrue(Thermals.read(s, (x, z) -> new Thermals.Sample(64, x < s.x() + 1)).column() != null, "two thirds warm");
        assertTrue(!Thermals.read(s, (x, z) -> x > s.x() ? null : new Thermals.Sample(64, true)).known());
    }

    @Test
    void warmAirLeansAndStops() {
        Thermals.Column c = new Thermals.Column(0, 0, 8, 64, 0, 9600);
        assertEquals(T.warm, Thermals.lift(T, c, Wind.Now.CALM, 0, 100, 0), 1e-9);
        assertEquals(T.warm, Thermals.lift(T, c, Wind.Now.CALM, 6.4, 100, 0), 1e-9);
        assertEquals(0, Thermals.lift(T, c, Wind.Now.CALM, 9.6, 100, 0), 1e-9);
        assertEquals(0, Thermals.lift(T, c, Wind.Now.CALM, 0, 160.5, 0), 1e-9);
        assertTrue(Thermals.lift(T, c, Wind.Now.CALM, 0, 150, 0) > 2);
        assertEquals(256, new Thermals.Column(0, 0, 8, 220, 0, 9600).top(T));
        assertEquals(0, Thermals.lift(T, new Thermals.Column(0, 0, 8, 220, 0, 9600), Wind.Now.CALM, 0, 257, 0), 1e-9);
        assertEquals(0, Thermals.lift(T, c, EAST, -3, 154, 0), 1e-9);
        assertTrue(Thermals.lift(T, c, EAST, 9, 150, 0) > 2, "leans downwind");
    }

    @Test
    void warmOnlyOnClearDays() {
        assertEquals(0, Thermals.daylight(1000, 0));
        assertEquals(1, Thermals.daylight(6000, 0));
        assertEquals(1, Thermals.daylight(24_000 * 5 + 6000, 0));
        assertEquals(0, Thermals.daylight(13_000, 0));
        assertEquals(0, Thermals.daylight(6000, 1));
        double was = 0;
        for (long t = 0; t < 24_000; t++) {
            double d = Thermals.daylight(t, 0);
            assertTrue(Math.abs(d - was) < 0.01);
            was = d;
        }
    }

    @Test
    void hotBlocks() {
        assertEquals(T.hot, Lift.hot(T, false, 0, 5), 1e-9);
        assertEquals(0, Lift.hot(T, false, 0, 16.5), 1e-9);
        assertEquals(0, Lift.hot(T, false, 3, 5), 1e-9);
        assertEquals(T.hot / 2, Lift.hot(T, false, 1.5, 5), 1e-9);
        assertEquals(0, Lift.hot(T, false, 0, -2), 1e-9);
        assertEquals(T.hot, Lift.hot(T, true, 0, 30), 1e-9);
        assertEquals(0, Lift.hot(T, true, 0, 40.5), 1e-9);
    }

    /** An island of the End from x = 0, its top at 60, nothing but void around it. */
    @Test
    void anIslandEdgeOverTheVoidLifts() {
        Lift.Ground island = (x, z) -> x >= 0 ? 60 : 0;
        Wind.Now end = new Wind.Now(1, 0, Wind.END);
        assertEquals(T.ridge, Lift.ridge(T, island, end, -8, 50, 0), 1e-9);
        assertEquals(0, Lift.ridge(T, island, end, -40, 50, 0), 1e-9);
        assertEquals(0, Lift.ridge(T, (x, z) -> 0, end, 0, 50, 0), 1e-9);
        assertEquals(0, Lift.ridge(T, island, end, 40, 62, 0), 1e-9);
    }
}
