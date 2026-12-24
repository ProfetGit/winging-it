package io.github.profetgit.wingingit.wind;

/**
 * One wind per world: where it blows and how hard, from the wind seed and the game time only, so every player and the
 * server agree without talking. Game time (not the time of day) drives it: {@code /time set} never makes it jump.
 */
public final class Wind {
    public static final double MIN = 3, MAX = 9;

    /** Direction it blows towards, as a unit vector, and its strength in blocks per second. */
    public record Now(double x, double z, double strength) {
        public static final Now CALM = new Now(1, 0, 0);
    }

    /** The End's wind never turns and never slackens. */
    public static final double END = 6;
    /** How much rain and thunder add to the wind, and what a gust adds at its height. */
    static final double RAIN = 0.3, THUNDER = 0.3, GUST = 0.35;
    /** One gust at most in each slot of ticks, this long, easing in and out over the ramp. */
    static final int GUST_SLOT = 160, GUST_SHORT = 40, GUST_LONG = 80, GUST_RAMP = 16;

    private Wind() {}

    /** At most 90 degrees in 10 minutes: the two swings together turn 0.0073 degrees a tick at most (90 / 12000 = 0.0075). */
    static double angle(long seed, double t) {
        return part(seed, 1) * Math.PI * 2
            + 2.0 * Math.sin(t * Math.PI * 2 / 168_000 + part(seed, 2) * Math.PI * 2)
            + 0.5 * Math.sin(t * Math.PI * 2 / 60_000 + part(seed, 3) * Math.PI * 2);
    }

    static double strength(long seed, double t) {
        double s = 0.55 + 0.3 * Math.sin(t * Math.PI * 2 / 31_000 + part(seed, 4) * Math.PI * 2)
            + 0.15 * Math.sin(t * Math.PI * 2 / 7_300 + part(seed, 5) * Math.PI * 2);
        return MIN + (MAX - MIN) * s;
    }

    public static Now at(long seed, double gameTime) {
        double a = angle(seed, gameTime);
        return new Now(Math.cos(a), Math.sin(a), strength(seed, gameTime));
    }

    public static Now end(long seed) {
        double a = part(seed, 6) * Math.PI * 2;
        return new Now(Math.cos(a), Math.sin(a), END);
    }

    /** The gust blowing at this moment of a storm, 0 (none) to 1. */
    public static double gust(long seed, double gameTime) {
        long slot = (long) Math.floor(gameTime / GUST_SLOT);
        long own = seed ^ (slot + 1) * 0x632BE59BD9B4E019L;
        if (part(own, 7) < 0.2) return 0;
        double length = GUST_SHORT + (GUST_LONG - GUST_SHORT) * part(own, 8);
        double in = gameTime - slot * GUST_SLOT - (GUST_SLOT - length) * part(own, 9);
        if (in <= 0 || in >= length) return 0;
        return (0.6 + 0.4 * part(own, 10)) * Lift.smooth(Math.min(in, length - in) / GUST_RAMP);
    }

    /** Times the wind's strength in this weather (rain and thunder levels as the game eases them) and gust. */
    public static double weather(double rain, double thunder, double gust) {
        return (1 + RAIN * rain + THUNDER * thunder) * (1 + GUST * gust);
    }

    /** 0..1 from the seed. */
    static double part(long seed, int k) {
        long z = seed + k * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return ((z ^ (z >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
