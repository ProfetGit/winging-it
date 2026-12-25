package io.github.profetgit.wingingit.flight;

/**
 * How the glider flies, in blocks and seconds. Everything is an energy account: height and speed trade against each
 * other through {@link #G}, and the air takes {@link #loss} out of the sum every second, so no dive, climb or turn can
 * end with more than it began with. Only rising air ({@link Air#up}) adds height.
 */
public final class GlidePhysics {
    /** The trade rate between speed and height (not the fall speed of the game, which is steeper). */
    public static final double G = 10.0;
    public static final double DT = 0.05;
    /** The game's own fall, for the part of the opening where the cloth isn't carrying yet. */
    public static final double FALL = 32.0;
    public static final double STALL = 5.0;
    private static final double MUSH = 3.0;

    /** The numbers a server may change ({@code config/wingingit.json}). */
    public static final class Tuning {
        public double cruise = 10, sink = 1.2, slow = 6, slowSink = 1.6, dive = 26, diveSink = 14, turn = 75;
    }

    /** What the pilot does: look pitch and yaw in degrees (down is positive), dive -1..1 (back is a flare), lean -1..1 (right is positive). */
    public record Input(double pitch, double yaw, double dive, double lean, boolean slowFalling) {}

    /** What the air does: rising speed, and the drift the wind gives. */
    public record Air(double up, double driftX, double driftZ) {
        public static final Air STILL = new Air(0, 0, 0);
    }

    /** Speed through the air. */
    public double speed;
    /** Angle of the flight path, radians, up is positive. */
    public double path;
    /** Where it heads, degrees (Minecraft yaw). */
    public double heading;
    /** Degrees per second, right is positive. */
    public double turning;
    /** Rising air as felt: follows the air by at most {@link #liftStep} a tick. */
    public double lift;
    public double driftX, driftZ;
    /** Ground velocity after the last step, blocks per second. */
    public double vx, vy, vz;
    /** Seconds since opening. */
    public double time;
    private double fallX, fallY, fallZ, vertical;
    private boolean lifted;
    /** How much faster than usual it opens: the harder the air hits the cloth, the quicker it snaps open. */
    private final double rush;

    public static final double UNFOLD = 0.25, CATCH = 0.35, LIFTED = 0.25;
    /** Most the felt lift changes in one tick, blocks per second. */
    public static final double LIFT_STEP = 0.25;

    /** Opens at a velocity in blocks per second, looking {@code yaw}. */
    public GlidePhysics(double x, double y, double z, double yaw) {
        vx = fallX = x;
        vy = fallY = y;
        vz = fallZ = z;
        rush = rush(y);
        double flat = Math.hypot(x, z);
        heading = flat > 1.5 ? Math.toDegrees(Math.atan2(-x, z)) : yaw;
        // a fall is worth less here than its speed looks: the game pulls harder than G, and the snap of the cloth eats some
        double fall = y < 0 ? y * y * G / FALL * 0.6 : 0;
        speed = Math.sqrt(flat * flat + fall);
        path = y < 0 ? Math.max(-1.0, Math.atan2(y, Math.max(flat, 3))) : 0;
        vertical = speed * Math.sin(path) - mush(speed);
    }

    /** 1 for a jump, 2 for a long fall. */
    static double rush(double y) {
        return 1 + clamp((-y - 12) / 18, 0, 1);
    }

    /** The fall in blocks that would end at this speed (blocks per second, down is negative) by the game's own rules. */
    public static double worth(double y) {
        return y < 0 ? y * y / (2 * FALL) : 0;
    }

    /** Height lost per second in steady flight at this speed. */
    public static double loss(Tuning t, double v) {
        if (v >= t.cruise) {
            double k = (v - t.cruise) / (t.dive - t.cruise);
            return t.sink + (t.diveSink - t.sink) * k * k;
        }
        if (v >= t.slow) {
            double k = (t.cruise - v) / (t.cruise - t.slow);
            return t.sink + (t.slowSink - t.sink) * k * k;
        }
        return t.slowSink * (0.6 + 0.4 * v / t.slow);
    }

    /** Below the stall speed the wing drops flat, which is what gives the speed back. */
    private static double mush(double v) {
        return MUSH * Math.max(0, 1 - v / STALL);
    }

    /** The speed a look angle asks for. */
    static double wanted(Tuning t, double pitch) {
        if (pitch >= 0) {
            double k = Math.min(1, pitch / 55);
            return t.cruise + (t.dive - t.cruise) * k;
        }
        return t.cruise + (t.slow - t.cruise) * Math.min(1, -pitch / 25);
    }

    public void step(Tuning t, Input in, Air air) {
        time += DT;
        double pitch = clamp(in.pitch + (in.dive > 0 ? 35 * in.dive : 22 * in.dive), -60, 85);
        double before = speed;
        steer(t, in);

        double bank = Math.toRadians(bank(t));
        double loss = loss(t, speed) * (1 + 0.6 * (1 / (Math.cos(bank) * Math.cos(bank)) - 1));
        if (in.dive < 0 && speed > t.slow) loss += 0.12 * -in.dive * speed;
        double ease = in.slowFalling ? 0.5 : 1;
        loss *= ease;

        // the path that would bring the speed to what the look asks for, held near where the look points
        double ask = wanted(t, pitch), accel = (ask - speed) / 0.8;
        double v = Math.max(speed, 1);
        double sine = clamp(-(speed * accel / G + loss - mush(speed) * ease) / v, -0.95, 0.95);
        // short of flying speed the nose drops on its own until it is back; held level it would crawl along sinking
        double dip = 12 + 33 * clamp((Math.min(ask, t.cruise) - speed) / 3, 0, 1);
        double low = -Math.toRadians(Math.max(speed < t.slow ? Math.max(dip, 25) : dip, pitch + 14)), high = Math.toRadians(Math.max(0, -pitch));
        double aim = clamp(Math.asin(sine), low, Math.max(low, high));
        // pulling the nose round costs, so a pull-out never pays back the whole dive
        double was = path;
        path += clamp((aim - path) * 6.0 * DT, -2.2 * DT, 2.2 * DT);
        loss += 0.04 * speed * Math.abs(path - was) / DT * (speed / t.dive);

        vertical = speed * Math.sin(path) - mush(speed) * ease;
        speed = Math.sqrt(Math.max(0, speed * speed - 2 * G * DT * (vertical + loss)));
        double mean = (before + speed) / 2;
        // the top speed holds whatever was carried in
        if (speed > t.dive * 1.15) speed = t.dive * 1.15;

        // rising air fills the cloth as it opens; after that it comes and goes gently
        if (air.up > 1 && time <= UNFOLD + CATCH) lifted = true;
        double give = lifted && time <= LIFTED ? 1.5 : LIFT_STEP;
        lift += clamp(air.up - lift, -give, give);
        double settle = 1 - Math.exp(-DT / 1.2);
        driftX += (air.driftX - driftX) * settle;
        driftZ += (air.driftZ - driftZ) * settle;

        double yaw = Math.toRadians(heading), flat = mean * Math.cos(path);
        double gx = -Math.sin(yaw) * flat + driftX, gz = Math.cos(yaw) * flat + driftZ, gy = vertical + lift;

        // the cloth unrolls while the body still falls, then takes the weight; rising air fills it sooner
        double hold = smooth(time * rush / (lifted ? LIFTED : UNFOLD + CATCH));
        if (hold < 1) {
            fallY -= FALL * DT * 0.7 * (1 - 0.7 * hold) * (lifted ? 0.7 : 1);
            vx = fallX + (gx - fallX) * hold;
            vy = fallY + (gy - fallY) * hold;
            vz = fallZ + (gz - fallZ) * hold;
        } else {
            vx = gx;
            vy = gy;
            vz = gz;
        }
    }

    private void steer(Tuning t, Input in) {
        double max = maxTurn(t, speed) * (in.lean != 0 ? 1.35 : 1);
        double off = wrap(in.yaw + in.lean * 40 - heading);
        double want = clamp(off * 2.6, -max, max);
        turning += clamp(want - turning, -260 * DT, 260 * DT);
        heading = wrap(heading + turning * DT);
    }

    static double maxTurn(Tuning t, double v) {
        return t.turn * clamp(t.cruise / Math.max(v, 1), 0.4, 1.3);
    }

    /** Lean of the wing into the turn, degrees, right is positive. */
    public double bank(Tuning t) {
        return clamp(turning / t.turn * 34, -40, 40);
    }

    /** True once the fall is caught. */
    public boolean caught() {
        return time * rush >= UNFOLD + CATCH;
    }

    /** A block took the speed (scraping along a wall): keep what is left. */
    public void slowed(double factor) {
        speed *= factor;
    }

    /** Height plus the height its speed is worth. */
    public double energy(double height) {
        return height + speed * speed / (2 * G);
    }

    public static double smooth(double v) {
        v = clamp(v, 0, 1);
        return v * v * (3 - 2 * v);
    }

    public static double wrap(double deg) {
        deg = deg % 360;
        return deg >= 180 ? deg - 360 : deg < -180 ? deg + 360 : deg;
    }

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
