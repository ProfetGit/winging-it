package io.github.profetgit.wingingit.wind;

/**
 * Where the air rises. Ridge: the wind meets ground that climbs in its way, read from the smoothed ground height at
 * five spots along the wind; behind a crest the air sinks a little. Campfire: a round column over the fire. The
 * strongest source counts, they never add up.
 */
public final class Lift {
    /** Ground height at a place; NaN where the world isn't loaded. */
    public interface Ground {
        double height(double x, double z);
    }

    /** The numbers a server may change. */
    public static final class Tuning {
        public double ridge = 4, reach = 24, lee = 1, fire = 5.5, fireHeight = 12, hayHeight = 28;
    }

    /** Where the five spots lie along the wind: behind the glider (upwind) to in front of it. */
    static final double[] SPOTS = {-20, -10, 0, 10, 20};
    /** Steepness that gives full lift, and the bumps too small to count. */
    static final double STEEP = 0.75, FLAT = 0.07;
    /** The column over a fire: full lift within the core, which widens as it rises, then an edge that thins out. */
    public static final double FIRE_CORE = 3, FIRE_WIDEN = 0.15, FIRE_EDGE = 4;

    private Lift() {}

    /** Rising speed at a point (below zero behind a crest), blocks per second. */
    public static double ridge(Tuning t, Ground ground, Wind.Now wind, double x, double y, double z) {
        if (wind.strength() <= 0) return 0;
        double here = ground.height(x, z);
        if (Double.isNaN(here)) return 0;
        double top = here, sum = 0, weight = 0;
        for (double s : SPOTS) {
            double h = s == 0 ? here : ground.height(x + wind.x() * s, z + wind.z() * s);
            // ground that isn't loaded counts as flat
            if (Double.isNaN(h)) h = here;
            top = Math.max(top, h);
            sum += s * (h - here);
            weight += s * s;
        }
        double slope = sum / weight;
        double over = y - top;
        double fade = 1 - smooth(over / t.reach);
        double blow = clamp(wind.strength() / 6, 0.5, 1);
        if (slope > 0) return t.ridge * blow * smooth((slope - FLAT) / (STEEP - FLAT)) * fade;
        return -t.lee * blow * smooth((-slope - FLAT) / (STEEP - FLAT)) * fade;
    }

    /** Rising speed over a lit campfire whose top is at (fx, fy, fz). */
    public static double fire(Tuning t, boolean hay, double fx, double fy, double fz, double x, double y, double z) {
        double up = y - fy, tall = hay ? t.hayHeight : t.fireHeight;
        if (up < -0.6 || up > tall) return 0;
        double off = Math.hypot(x - fx, z - fz);
        return t.fire * (1 - smooth((off - FIRE_CORE - FIRE_WIDEN * Math.max(0, up)) / FIRE_EDGE)) * (1 - smooth((up - tall + 4) / 4));
    }

    /** The one that counts: the strongest rise, or the sink when nothing rises. */
    public static double strongest(double a, double b) {
        return a > 0 || b > 0 ? Math.max(a, b) : Math.min(a, b);
    }

    static double smooth(double v) {
        v = clamp(v, 0, 1);
        return v * v * (3 - 2 * v);
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
