package io.github.profetgit.wingingit.flight;

/**
 * The server's eye on a glide: once a second it compares the height and speed a player has with what they had and what
 * the air there could have given. A real flight always loses against that sum, so the surplus stays near zero.
 */
public final class GlideWatch {
    private static final int EVERY = 20;
    /** Surplus height that folds the glider: room for lag, a push from an explosion, a rough guess of the air. */
    static final double LIMIT = 30;
    /** Height given up earlier counts for this much: a late packet reads as fast, and as slow right after. */
    private static final double CREDIT = -15;
    /** The most any flight climbs, averaged over 3 s. */
    static final double CLIMB = 8;

    private int tick, fast;
    private double x, y, z, energy, given, surplus;
    private boolean started;

    public void reset() {
        started = false;
        tick = fast = 0;
        surplus = given = 0;
    }

    /** A tick fast and low, which charges a soar. */
    public void skimmed() {
        given += 0.45;
    }

    /** Every tick with the position and the rising air there; true when the flight can't be real. */
    public boolean impossible(double px, double py, double pz, double lift) {
        given += Math.max(0, lift) * GlidePhysics.DT;
        if (++tick % EVERY != 0) {
            if (tick == 1) keep(px, py, pz);
            return false;
        }
        double rose = py - y;
        double speed = Math.sqrt((px - x) * (px - x) + rose * rose + (pz - z) * (pz - z)) / (EVERY * GlidePhysics.DT);
        double now = py + speed * speed / (2 * GlidePhysics.G);
        if (started) surplus = Math.max(CREDIT, surplus + now - energy - given * 1.5 - 0.5);
        started = tick >= 2 * EVERY;
        energy = now;
        given = 0;
        fast = rose > CLIMB + Math.max(0, lift) ? fast + 1 : 0;
        keep(px, py, pz);
        return surplus > LIMIT || fast >= 3;
    }

    private void keep(double px, double py, double pz) {
        x = px;
        y = py;
        z = pz;
    }
}
