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
    void glidesEightToOne() {
        GlidePhysics g = cruising();
        fly(g, 400, 0, 0, 0, Air.STILL);
        assertEquals(8, z / -y, 0.8, "glide ratio");
        assertEquals(10, g.speed, 0.5, "cruise speed");
    }

    @Test
    void slowFlightSinksMoreAndHolds() {
        GlidePhysics g = cruising();
        fly(g, 200, -30, 0, 0, Air.STILL);
        y = 0;
        fly(g, 200, -30, 0, 0, Air.STILL);
        assertEquals(6, g.speed, 0.6);
        assertEquals(-1.6, y / 10, 0.25);
    }

    @Test
    void diveReachesTopSpeed() {
        GlidePhysics g = cruising();
        fly(g, 200, 60, 0, 0, Air.STILL);
        assertEquals(26, g.speed, 1.5);
        assertEquals(-14, g.vy, 1.5);
    }

    @Test
    void diveAndPullOutNeverGainHeightAndGiveBackAtMostSeventyPercent() {
        double best = 0;
        for (int down = 10; down <= 140; down += 10)
            for (int look = 20; look <= 90; look += 10)
                for (int up = -60; up <= -10; up += 10) {
                    GlidePhysics g = cruising();
                    fly(g, down, look, 0, 0, Air.STILL);
                    double low = y, peak = y;
                    double spentAt = 0;
                    for (int i = 0; i < 200; i++) {
                        fly(g, 1, up, 0, 0, Air.STILL);
                        low = Math.min(low, y);
                        if (y > peak || i == 0) peak = y;
                        if (y == low) peak = y;
                        spentAt = Math.max(spentAt, peak - low);
                    }
                    assertTrue(low + spentAt < 0, "gained height: down " + down + " look " + look + " up " + up);
                    if (low < -8) best = Math.max(best, spentAt / -low);
                }
        System.out.println("best pull-out " + best);
        assertTrue(best <= 0.70, "gave back " + best);
        assertTrue(best >= 0.40, "a pull-out should feel worth it: " + best);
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
                g.step(T, new Input(pitch, yaw, dive, lean, false), Air.STILL);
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
    void turnsAtSeventyFiveDegreesASecond() {
        GlidePhysics g = cruising();
        double turned = 0;
        for (int i = 0; i < 100; i++) {
            double was = g.heading;
            g.step(T, new Input(0, g.heading + 120, 0, 0, false), Air.STILL);
            if (i >= 60) turned += GlidePhysics.wrap(g.heading - was);
        }
        assertEquals(75, turned / 2, 6);
    }

    @Test
    void liftIsFeltGently() {
        GlidePhysics g = cruising();
        double was = g.lift;
        for (int i = 0; i < 60; i++) {
            fly(g, 1, 0, 0, 0, new Air(i < 30 ? 4 : -1, 0, 0));
            assertTrue(Math.abs(g.lift - was) <= 0.3);
            was = g.lift;
        }
    }
}
