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

    /** 0..1 from the seed. */
    private static double part(long seed, int k) {
        long z = seed + k * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return ((z ^ (z >>> 31)) >>> 11) * 0x1.0p-53;
    }
}
