package io.github.profetgit.wingingit.wind;

/** Where the air rises: a round column over a lit campfire, and nowhere else. */
public final class Lift {
    /** The numbers a server may change. */
    public static final class Tuning {
        public double fire = 5.5, fireHeight = 12, hayHeight = 28;
    }

    /** The column over a fire: full lift within the core, which widens as it rises, then an edge that thins out. */
    public static final double FIRE_CORE = 3, FIRE_WIDEN = 0.15, FIRE_EDGE = 4;

    private Lift() {}

    /** Rising speed over a lit campfire whose top is at (fx, fy, fz), blocks per second. */
    public static double fire(Tuning t, boolean hay, double fx, double fy, double fz, double x, double y, double z) {
        double up = y - fy, tall = hay ? t.hayHeight : t.fireHeight;
        if (up < -0.6 || up > tall) return 0;
        double off = Math.hypot(x - fx, z - fz);
        return t.fire * (1 - smooth((off - FIRE_CORE - FIRE_WIDEN * Math.max(0, up)) / FIRE_EDGE)) * (1 - smooth((up - tall + 4) / 4));
    }

    public static double smooth(double v) {
        v = v < 0 ? 0 : Math.min(v, 1);
        return v * v * (3 - 2 * v);
    }
}
