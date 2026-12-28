package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.profetgit.wingingit.wind.Lift;
import org.junit.jupiter.api.Test;

class CampfireTest {
    private static final Lift.Tuning T = new Lift.Tuning();

    @Test
    void aFireLiftsAndHayLiftsHigher() {
        assertEquals(T.fire, Lift.fire(T, false, 0, 64, 0, 0, 66, 0), 1e-9);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 0, 76.5, 0), 1e-9);
        assertTrue(Lift.fire(T, true, 0, 64, 0, 0, 84, 0) > 3);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 7.5, 66, 0), 1e-9);
        assertEquals(0, Lift.fire(T, false, 0, 64, 0, 0, 62, 0), 1e-9);
    }
}
