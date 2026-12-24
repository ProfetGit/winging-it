package io.github.profetgit.wingingit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.profetgit.wingingit.flight.Trip;
import org.junit.jupiter.api.Test;

class TripTest {
    @Test
    void countsTheWayOverTheGroundAndTheHighestPoint() {
        Trip t = new Trip(100);
        t.step(0, 100, 0);
        t.step(3, 120, 4);
        t.step(3, 90, 10);
        assertEquals(11, t.distance, 1e-9);
        assertEquals(20, t.high, 1e-9);
    }

    @Test
    void foldedStretchesAndJumpsDoNotCount() {
        Trip t = new Trip(0);
        t.step(0, 0, 0);
        t.pause();
        t.step(20, 0, 0);
        t.step(500, 0, 0);
        t.step(501, 0, 0);
        assertEquals(1, t.distance, 1e-9);
    }

    @Test
    void takeOffIsTheLedgeFallenFromButNotGroundFarBelow() {
        assertEquals(80, Trip.takeOff(80, 74));
        assertEquals(74, Trip.takeOff(-60, 74));
        assertEquals(74, Trip.takeOff(Double.NaN, 74));
    }
}
