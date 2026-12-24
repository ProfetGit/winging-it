package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.flight.GlidePhysics.Air;
import io.github.profetgit.wingingit.flight.GlidePhysics.Input;
import io.github.profetgit.wingingit.flight.GlideWatch;
import java.util.Random;
import org.junit.jupiter.api.Test;

class GlideWatchTest {
    /** Wild but honest flying, in lift and out, with packets that bunch up: never folded. */
    @Test
    void honestFlightsPass() {
        Random r = new Random(3);
        GlidePhysics.Tuning t = new GlidePhysics.Tuning();
        for (int run = 0; run < 200; run++) {
            GlidePhysics g = new GlidePhysics(r.nextDouble() * 5, -r.nextDouble() * 30, 5, 0);
            GlideWatch w = new GlideWatch();
            double x = 0, y = 200, z = 0, sx = 0, sy = 200, sz = 0, pitch = 0, yaw = 0, up = 0;
            int lag = 0;
            for (int i = 0; i < 2400; i++) {
                if (r.nextInt(25) == 0) {
                    pitch = r.nextDouble() * 150 - 75;
                    yaw += r.nextDouble() * 200 - 100;
                }
                if (r.nextInt(80) == 0) up = r.nextInt(3) == 0 ? 4 : r.nextInt(2) == 0 ? -1 : 0;
                g.step(t, new Input(pitch, yaw, 0, 0, false), new Air(up, 1.5, 1));
                x += g.vx * 0.05;
                y += g.vy * 0.05;
                z += g.vz * 0.05;
                if (lag > 0) lag--;
                else {
                    sx = x;
                    sy = y;
                    sz = z;
                    if (r.nextInt(100) == 0) lag = r.nextInt(8);
                }
                assertFalse(w.impossible(sx, sy, sz, up), "run " + run + " tick " + i);
            }
        }
    }

    @Test
    void climbingInStillAirIsCaught() {
        for (double rate : new double[] {2, 5, 12}) {
            GlideWatch w = new GlideWatch();
            int at = -1;
            for (int i = 0; i < 600 && at < 0; i++) if (w.impossible(i * 0.5, 100 + i * rate * 0.05, 0, 0)) at = i;
            assertTrue(at > 0, "climb of " + rate + " a second went unseen");
        }
    }
}
