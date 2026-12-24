package io.github.profetgit.wingingit.flight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The server's record of one flight, from take-off to touching ground, however often the glider was folded on the way.
 * Saved on the player, so a flight left halfway goes on after rejoining. Lengths in blocks.
 */
public final class Trip {
    /** A step longer than this in one tick is a jump, not flying. */
    private static final double JUMP = 50;

    public static final Codec<Trip> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.DOUBLE.fieldOf("from").forGetter(t -> t.from),
        Codec.DOUBLE.fieldOf("distance").forGetter(t -> t.distance),
        Codec.DOUBLE.fieldOf("high").forGetter(t -> t.high),
        Codec.BOOL.fieldOf("open").forGetter(t -> t.open)).apply(i, Trip::new));

    /** Height of the take-off. */
    public double from;
    /** Flown over the ground, and the highest point above the take-off. */
    public double distance, high;
    /** The glider is open right now: what decides the safe fall after rejoining. */
    public boolean open;

    private double x, z;
    private boolean placed;

    public Trip(double from) {
        this.from = from;
    }

    private Trip(double from, double distance, double high, boolean open) {
        this.from = from;
        this.distance = distance;
        this.high = high;
        this.open = open;
    }

    /**
     * Where the glide started from: the ground last stood on when the player dropped off it, else where it opened.
     * {@code ground} is NaN when there is none.
     */
    public static double takeOff(double ground, double opened) {
        return ground > opened ? ground : opened;
    }

    /** One tick of open flight; returns the blocks flown in it. */
    public double step(double px, double py, double pz) {
        double went = placed ? Math.hypot(px - x, pz - z) : 0;
        if (went > JUMP) went = 0;
        x = px;
        z = pz;
        placed = true;
        distance += went;
        high = Math.max(high, py - from);
        return went;
    }

    /** Folded: the way covered until it opens again doesn't count. */
    public void pause() {
        placed = false;
    }
}
