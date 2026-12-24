package io.github.profetgit.wingingit.wind;

import org.jspecify.annotations.Nullable;

/**
 * Warm air over warm ground. The world is cut into cells, each with at most one column, whose place comes from the wind
 * seed, the cell and the game time alone; it exists when the ground there is mostly warm. Every few minutes the columns
 * move, one cell at a time.
 */
public final class Thermals {
    public static final int CELL = 96;
    /** Ticks a column stands, and ticks it takes to come and go. */
    public static final int PERIOD = 9600, FADE = 400;
    /** Full width, and the blocks over which the edge and the top thin out. */
    public static final double THIN = 12, WIDE = 18, EDGE = 3, TOP = 12;
    public static final int CEILING = 256;
    /** Ticks of the day between which the ground is warm enough. */
    static final int MORNING = 2000, SUNSET = 12000;
    /** Columns stay this far inside their cell, and reach at most this far out of it, leaning and all. */
    static final int MARGIN = 16, REACH = 24;
    private static final double LEAN = 0.015, MOST_LEAN = 0.12;

    /** The surface block at a place: the first free height over it, and whether it gives off warmth. */
    public record Sample(int height, boolean warm) {}

    public interface Surface {
        /** Null where the world isn't loaded. */
        @Nullable Sample at(int x, int z);
    }

    /** Where a cell's column would stand, and between which game times. */
    public record Spot(double x, double z, double radius, long from, long to) {}

    public record Column(double x, double z, double radius, double ground, long from, long to) {
        /** 0..1 as it comes and goes. */
        public double life(long time) {
            return Lift.smooth((time - from) / (double) FADE) * Lift.smooth((to - time) / (double) FADE);
        }

        public double top(Lift.Tuning t) {
            return Math.min(ground + t.warmHeight, CEILING);
        }

        /** How far downwind of its foot the middle of the column stands at a height, per unit of wind direction. */
        public double lean(Wind.Now wind, double y) {
            return Math.min(MOST_LEAN, wind.strength() * LEAN) * Math.max(0, y - ground);
        }
    }

    private Thermals() {}

    public static Spot spot(long seed, int cx, int cz, long time) {
        long cell = seed ^ cx * 0x9E6C63D0876A9A99L ^ cz * 0xD6E8FEB86659FD93L;
        long shift = (long) (Wind.part(cell, 11) * PERIOD), slot = Math.floorDiv(time + shift, PERIOD);
        long own = cell + slot * 0x632BE59BD9B4E019L;
        double x = cx * CELL + MARGIN + Wind.part(own, 12) * (CELL - 2 * MARGIN);
        double z = cz * CELL + MARGIN + Wind.part(own, 13) * (CELL - 2 * MARGIN);
        double radius = (THIN + (WIDE - THIN) * Wind.part(own, 14)) / 2;
        long from = slot * PERIOD - shift;
        return new Spot(x, z, radius, from, from + PERIOD);
    }

    /** Looks at nine spots in the foot: the column if most are warm, {@code known} false while any isn't loaded. */
    public record Read(boolean known, @Nullable Column column) {}

    public static Read read(Spot s, Surface surface) {
        int[] heights = new int[9];
        int warm = 0;
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI / 4, r = i == 8 ? 0 : s.radius * 0.7;
            Sample at = surface.at((int) Math.floor(s.x + Math.cos(a) * r), (int) Math.floor(s.z + Math.sin(a) * r));
            if (at == null) return new Read(false, null);
            heights[i] = at.height;
            if (at.warm) warm++;
        }
        java.util.Arrays.sort(heights);
        return new Read(true, warm >= 5 ? new Column(s.x, s.z, s.radius, heights[4], s.from, s.to) : null);
    }

    /** How warm the day is, 0..1: from two hours after sunrise to sunset, and only when the sky is clear. */
    public static double daylight(long clock, double rain) {
        long t = Math.floorMod(clock, 24000L);
        return Lift.smooth((t - MORNING) / (double) FADE) * Lift.smooth((SUNSET - t) / (double) FADE) * (1 - Lift.smooth(rain * 3));
    }

    /** Rising speed at a point from one column, at full warmth and life. */
    public static double lift(Lift.Tuning t, Column c, Wind.Now wind, double x, double y, double z) {
        double top = c.top(t);
        if (y < c.ground - 1 || y > top) return 0;
        double lean = c.lean(wind, y);
        double off = Math.hypot(x - c.x - wind.x() * lean, z - c.z - wind.z() * lean);
        return t.warm * (1 - Lift.smooth((off - c.radius + EDGE / 2) / EDGE)) * (1 - Lift.smooth((y - top + TOP) / TOP));
    }
}
