package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.flight.GlidePhysics.Air;
import io.github.profetgit.wingingit.flight.GlidePhysics.Input;
import org.junit.jupiter.api.Test;

class FlightTest {
    private static final GlidePhysics.Tuning T = new GlidePhysics.Tuning();
    private double x, y, z;

    private GlidePhysics cruising() {
        GlidePhysics g = new GlidePhysics(0, 0, 10, 0);
        fly(g, 200, 0, 0, 0, Air.STILL);
        x = y = z = 0;
        return g;
    }

    private void fly(GlidePhysics g, int ticks, double pitch, double yaw, double dive, Air air) {
        for (int i = 0; i < ticks; i++) {
            g.step(T, new Input(pitch, yaw, dive, 0, false), air);
            x += g.vx * GlidePhysics.DT;
            y += g.vy * GlidePhysics.DT;
            z += g.vz * GlidePhysics.DT;
        }
    }

    @Test
    void glidesSixteenToOne() {
        GlidePhysics g = cruising();
        fly(g, 400, 0, 0, 0, Air.STILL);
        assertEquals(16.6, z / -y, 0.8, "glide ratio");
        assertEquals(10, g.speed, 0.5, "cruise speed");
    }

    @Test
    void slowFlightSinksMoreAndHolds() {
        GlidePhysics g = cruising();
        fly(g, 200, -30, 0, 0, Air.STILL);
        y = 0;
        fly(g, 200, -30, 0, 0, Air.STILL);
        assertEquals(6, g.speed, 0.6);
        assertEquals(-0.9, y / 10, 0.25);
    }

    @Test
    void diveGoesWhereYouLookAndStopsGettingFaster() {
        GlidePhysics g = cruising();
        fly(g, 50, 45, 0, 0, Air.STILL);
        assertTrue(g.speed > 24, "a dive must gather quickly: " + g.speed);
        assertEquals(-45, Math.toDegrees(g.path), 3);
        fly(g, 300, 45, 0, 0, Air.STILL);
        assertTrue(g.speed > T.dive && g.speed < T.dive * 1.15, "speed " + g.speed);
    }

    @Test
    void swoopsGiveBackMostOfTheDiveAndNeverAllOfIt() {
        double best = 0, usual = 1;
        for (int down = 10; down <= 140; down += 10)
            for (int look = 20; look <= 90; look += 10)
                for (int up = -60; up <= -10; up += 10) {
                    GlidePhysics g = cruising();
                    fly(g, down, look, 0, 0, Air.STILL);
                    double low = y, peak = y;
                    // down to the bottom of it, then up until it sinks again
                    for (int i = 0; i < 60 && (g.vy < 0 || i < 2); i++) {
                        fly(g, 1, up, 0, 0, Air.STILL);
                        low = Math.min(low, y);
                    }
                    peak = low;
                    for (int i = 0; i < 200 && g.vy > 0; i++) {
                        fly(g, 1, up, 0, 0, Air.STILL);
                        peak = Math.max(peak, y);
                    }
                    assertTrue(peak < 1.5, "gained height: down " + down + " look " + look + " up " + up + ": " + peak);
                    double share = (peak - low) / -low;
                    if (low < -20) best = Math.max(best, share);
                    // what a player does: two seconds down at the valley, then up at the sky
                    if (look >= 30 && look <= 50 && down >= 30 && down <= 50 && up <= -30) usual = Math.min(usual, share);
                }
        System.out.println("best swoop " + best + ", worst usual one " + usual);
        assertTrue(best <= 0.85, "gave back " + best);
        assertTrue(usual >= 0.60, "a swoop must feel worth it: " + usual);
    }

    @Test
    void turnsStayQuickAtSpeed() {
        GlidePhysics g = cruising();
        fly(g, 60, 45, 0, 0, Air.STILL);
        double from = g.heading;
        fly(g, 30, 20, 90, 0, Air.STILL);
        assertTrue(Math.abs(GlidePhysics.wrap(g.heading - from)) > 70, "turned " + (g.heading - from) + " in 1.5 s at speed " + g.speed);
    }

    @Test
    void skimmingCarriesFarther() {
        double[] over = new double[2];
        for (int low = 0; low < 2; low++) {
            GlidePhysics g = cruising();
            fly(g, 50, 45, 0, 0, Air.STILL);
            fly(g, 14, 0, 0, 0, Air.STILL);
            z = 0;
            while (g.speed > 12) fly(g, 1, 0, 0, 0, new Air(0, low == 1 ? 1 : 100, low == 1 ? 0 : Air.FREE));
            over[low] = z;
        }
        System.out.println("level run from a dive: high up " + over[0] + ", skimming " + over[1]);
        assertTrue(over[1] > over[0] * 1.5 && over[1] > 150, "skimmed " + over[1] + " against " + over[0]);
    }

    @Test
    void theLandPushesOnlyAFastFlight() {
        GlidePhysics fast = cruising();
        fly(fast, 40, 45, 0, 0, Air.STILL);
        fly(fast, 12, 20, 0, 0, new Air(0, 2, 0.1));
        assertTrue(fast.path > 0, "still going down at " + fast.path);
        GlidePhysics slow = cruising();
        fly(slow, 40, 0, 0, 0, new Air(0, 2, 0.1));
        assertTrue(slow.vy < -0.5, "a slow glider must be let down: " + slow.vy);
        GlidePhysics braking = cruising();
        fly(braking, 40, 45, 0, 0, Air.STILL);
        fly(braking, 80, 0, 0, -1, new Air(0, 2, 0.1));
        assertTrue(braking.speed < 11, "braking left " + braking.speed);
    }

    @Test
    void aBarrelRollSlipsAsideAndCostsHeight() {
        GlidePhysics g = cruising(), h = cruising();
        double e = g.energy(0);
        assertTrue(g.roll(1));
        assertTrue(!g.roll(1), "one at a time");
        x = y = z = 0;
        for (int i = 0; i < 20; i++) {
            fly(g, 1, 0, 0, 0, Air.STILL);
            assertTrue(g.energy(y) <= e + 1e-6);
            e = g.energy(y);
        }
        // heading 0 looks along z, right is towards -x
        assertEquals(-3.2, x, 0.4, "slip");
        assertEquals(0, g.roll);
        double rolled = g.energy(y);
        y = 0;
        fly(h, 20, 0, 0, 0, Air.STILL);
        assertEquals(1.6, h.energy(y) - rolled, 0.5, "cost");
    }

    @Test
    void aRunningStartDoesNotSag() {
        GlidePhysics g = new GlidePhysics(0, 0, 5.6, 0).running();
        x = y = z = 0;
        fly(g, 40, 0, 0, 0, Air.STILL);
        assertTrue(y > -4, "sank " + y);
        assertTrue(g.speed > 9, "speed " + g.speed);
    }

    @Test
    void noWayOfFlyingMakesEnergyInStillAir() {
        java.util.Random r = new java.util.Random(7);
        for (int run = 0; run < 300; run++) {
            GlidePhysics g = cruising();
            double e = g.energy(y);
            double pitch = 0, yaw = 0, dive = 0, lean = 0;
            for (int i = 0; i < 1200; i++) {
                if (r.nextInt(12) == 0) {
                    pitch = r.nextDouble() * 180 - 90;
                    yaw += r.nextDouble() * 240 - 120;
                    dive = r.nextInt(3) - 1;
                    lean = r.nextInt(3) - 1;
                }
                if (r.nextInt(60) == 0) g.roll(r.nextBoolean() ? 1 : -1);
                if (r.nextInt(200) == 0) g.skipped();
                // the soar off a skim is the one thing that adds height, on purpose
                g.charge = 0;
                g.step(T, new Input(pitch, yaw, dive, lean, false), r.nextInt(3) == 0 ? Air.STILL : new Air(0, r.nextDouble() * 6, r.nextDouble() - 0.5));
                y += g.vy * GlidePhysics.DT;
                double now = g.energy(y);
                assertTrue(now <= e + 1e-6, "energy grew by " + (now - e));
                e = now;
            }
        }
    }

    @Test
    void aFallIsNotASlingshot() {
        for (double fall = 0; fall <= 60; fall += 5) {
            x = y = z = 0;
            GlidePhysics g = new GlidePhysics(0, -fall, 4, 0);
            // height the fall cost in the game's own gravity
            double spent = fall * fall / (2 * GlidePhysics.FALL), top = -1e9, low = 0;
            for (int i = 0; i < 200; i++) {
                fly(g, 1, -45, 0, 0, Air.STILL);
                low = Math.min(low, y);
                top = i > 12 ? Math.max(top, y) : top;
            }
            assertTrue(top < spent + 0.5, "fell at " + fall + ", rose to " + top + " above the opening, fall cost " + spent);
        }
    }

    @Test
    void aLongFallIsCaughtWithinTenBlocks() {
        GlidePhysics g = new GlidePhysics(0, -38, 1, 0);
        y = 0;
        while (!g.caught()) fly(g, 1, 0, 0, 0, Air.STILL);
        assertTrue(y > -10, "fell " + y);
        assertTrue(GlidePhysics.worth(g.vy) < 3, "still falling at " + g.vy);
    }

    @Test
    void theStallGivesSpeedBack() {
        GlidePhysics g = new GlidePhysics(0, 0, 0, 0);
        fly(g, 60, 0, 0, 0, Air.STILL);
        assertTrue(g.speed > 6, "speed " + g.speed);
        assertTrue(y > -14, "lost " + y);
    }

    @Test
    void turnsAtTheRateInTheRules() {
        GlidePhysics g = cruising();
        double turned = 0;
        for (int i = 0; i < 100; i++) {
            double was = g.heading;
            g.step(T, new Input(0, g.heading + 120, 0, 0, false), Air.STILL);
            if (i >= 60) turned += GlidePhysics.wrap(g.heading - was);
        }
        assertEquals(T.turn, turned / 2, 8);
    }

    @Test
    void liftIsFeltGently() {
        GlidePhysics g = cruising();
        double was = g.lift;
        for (int i = 0; i < 60; i++) {
            fly(g, 1, 0, 0, 0, new Air(i < 30 ? 4 : -1));
            assertTrue(Math.abs(g.lift - was) <= 0.3);
            was = g.lift;
        }
    }
}
