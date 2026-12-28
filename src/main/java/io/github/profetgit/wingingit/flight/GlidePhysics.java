package io.github.profetgit.wingingit.flight;

/**
 * How the glider flies, in blocks and seconds. Everything is an energy account: height and speed trade against each
 * other through {@link #G}, and the air takes {@link #loss} out of the sum every second, so no dive, climb or turn can
 * end with more than it began with. Only rising air ({@link Air#up}) adds height.
 */
public final class GlidePhysics {
    /** The trade rate between speed and height (not the fall speed of the game, which is steeper). */
    public static final double G = 13.0;
    public static final double DT = 0.05;
    /** The game's own fall, for the part of the opening where the cloth isn't carrying yet. */
    public static final double FALL = 32.0;
    public static final double STALL = 5.0;
    private static final double MUSH = 3.0;
    /** How quickly the path follows the look, per second. */
    private static final double PULL = 8.5;

    /** The numbers a server may change ({@code config/wingingit.json}). */
    public static final class Tuning {
        public double cruise = 10, sink = 0.6, slow = 6, slowSink = 0.9, dive = 32, diveSink = 17, turn = 100;
    }

    /** What the pilot does: look pitch and yaw in degrees (down is positive), dive -1..1 (back is a flare), lean -1..1 (right is positive). */
    public record Input(double pitch, double yaw, double dive, double lean, boolean slowFalling) {}

    /**
     * What the air does: rising speed. {@code under} is how far below the feet land or water lies, {@code clear} the least
     * path angle (radians, up is positive) that stays clear of the land ahead.
     */
    public record Air(double up, double under, double clear) {
        public static final double FREE = -Math.PI / 2;
        public static final Air STILL = new Air(0);

        public Air(double up) {
            this(up, 100, FREE);
        }
    }

    /** Speed through the air. */
    public double speed;
    /** Angle of the flight path, radians, up is positive, and how fast it bends, radians per second. */
    public double path, bending;
    /** Where it heads, degrees (Minecraft yaw). */
    public double heading;
    /** Degrees per second, right is positive. */
    public double turning;
    /** How much the air close over the land carries, 0..1. */
    public double skim;
    /** A barrel roll: 0 when there is none, else how far through it is (0..1), and its side (right is 1). */
    public double roll;
    public int rollSide;
    private double rest;
    /** Rising air as felt: follows the air by at most {@link #liftStep} a tick. */
    public double lift;
    /** Built up by skimming fast and low, 0..1; looking up spends it on height. */
    public double charge;
    /** What the next soar is worth, 1 down towards nothing: each takes some, and only standing on the ground gives it back. */
    public double vigour = 1;
    static final double TIRE = 0.65;
    /** Set when a charge has just been spent; whoever plays the sound takes it back. */
    public boolean soared;
    /** Height a boost still owes, and how fast it is being paid. */
    private double owed, thrown;
    /** A charge from this much can be spent; a full one is worth this many blocks. */
    public static final double READY = 0.35, SOAR = 24;
    static final double FILL = 2.5, DRAIN = 25, SOAR_PITCH = -12;
    /** Ground velocity after the last step, blocks per second. */
    public double vx, vy, vz;
    /** Seconds since opening. */
    public double time;
    private double fallX, fallY, fallZ, vertical;
    private boolean lifted;
    /** How much faster than usual it opens: the harder the air hits the cloth, the quicker it snaps open. */
    private final double rush;

    public static final double UNFOLD = 0.25, CATCH = 0.35, LIFTED = 0.25;
    /** A barrel roll: seconds, how fast it slips sideways at its height, the height it costs, and the pause after it. */
    public static final double ROLL = 0.75, SLIP = 8.5;
    static final double ROLL_COST = 1.6, ROLL_REST = 0.3;
    /** A run off an edge carries you straight into the glide: the least speed after one. */
    static final double RUNNING = 9.2;
    /** Air close over land and water carries better: from this height down, and the share of the loss it takes away. */
    static final double SKIM = 5, SKIM_SAVES = 0.55;
    /** Braking: the drag it adds, a share of the speed, and how much faster it then sinks at a crawl. */
    static final double BRAKE = 0.3, SETTLE = 1.6;
    /** The share of the loss that a steep path takes away. */
    static final double FREE_SAVES = 0.6;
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

    /** Opened straight after running off the ground: no sagging away before it flies. */
    public GlidePhysics running() {
        if (Math.hypot(fallX, fallZ) > 3) speed = Math.max(speed, RUNNING);
        return this;
    }

    /** Thrown up this many blocks over the next second or two, speed untouched. */
    public void boost(double blocks) {
        owed += blocks;
    }

    /** Starts a barrel roll to that side (right is positive); false while it can't. */
    public boolean roll(int side) {
        if (roll > 0 || rest > 0 || !caught() || speed < STALL + 1) return false;
        roll = 1e-9;
        rollSide = side < 0 ? -1 : 1;
        return true;
    }

    /** 1 for a jump, 2 for a long fall. */
    static double rush(double y) {
        return 1 + clamp((-y - 12) / 18, 0, 1);
    }

    /** The fall in blocks that would end at this speed (blocks per second, down is negative) by the game's own rules. */
    public static double worth(double y) {
        return y < 0 ? y * y / (2 * FALL) : 0;
    }

    /** Height lost per second in steady flight at this speed: little up to about twice the cruise, then the air is a wall. */
    public static double loss(Tuning t, double v) {
        if (v >= t.cruise) {
            double k = (v - t.cruise) / (t.dive - t.cruise);
            return t.sink + (t.diveSink - t.sink) * (0.17 * k + 0.28 * k * k) + wall(t, v);
        }
        if (v >= t.slow) {
            double k = (t.cruise - v) / (t.cruise - t.slow);
            return t.sink + (t.slowSink - t.sink) * k * k;
        }
        return t.slowSink * (0.6 + 0.4 * v / t.slow);
    }

    /** The part of the loss that keeps a dive from going on for ever faster. */
    private static double wall(Tuning t, double v) {
        double k = Math.max(0, (v - t.cruise) / (t.dive - t.cruise));
        return (t.diveSink - t.sink) * 0.55 * Math.pow(k, 6);
    }

    /** Below the stall speed the wing drops flat, which is what gives the speed back. */
    private static double mush(double v) {
        return MUSH * Math.max(0, 1 - v / STALL);
    }

    /** The speed kept while looking level or up. */
    static double wanted(Tuning t, double pitch) {
        return pitch >= 0 ? t.cruise : t.cruise + (t.slow - t.cruise) * Math.min(1, -pitch / 25);
    }

    /**
     * Looking down it goes where you look; the first few degrees count for little, since heads hang a bit anyway. Low and
     * fast every degree counts ({@code fine} 0..1): there you pick your line over the land.
     */
    private static double down(double pitch, double fine) {
        double share = smooth(pitch / 38);
        return Math.toRadians(pitch * (share + (1 - share) * fine));
    }

    public void step(Tuning t, Input in, Air air) {
        time += DT;
        double pitch = clamp(in.pitch + (in.dive > 0 ? 35 * in.dive : 8 * in.dive), -70, 80);
        double before = speed;
        steer(t, in);
        double slip = rolling();

        double swift = smooth((speed - 1.1 * t.cruise) / (0.5 * t.cruise));
        skim = swift * smooth((SKIM - air.under) / (SKIM - 1.5));
        charge = skim > 0.2 ? Math.min(1, charge + skim * DT / FILL) : Math.max(0, charge - DT / DRAIN);
        if (charge >= READY && in.pitch < SOAR_PITCH) {
            boost(charge * SOAR * vigour);
            vigour *= TIRE;
            charge = 0;
            soared = true;
        }
        double bank = Math.toRadians(bank(t));
        // steep down or steep up the wing hardly works: a dive gathers quickly, and a swoop keeps most of what it earned
        double wall = wall(t, speed), free = 1 - FREE_SAVES * smooth((Math.abs(Math.sin(path)) - 0.15) / 0.35);
        double loss = ((loss(t, speed) - wall) * free + wall) * (1 + 0.35 * (1 / (Math.cos(bank) * Math.cos(bank)) - 1));
        if (in.dive >= 0) loss *= 1 - SKIM_SAVES * skim;
        else if (speed > t.slow) loss += BRAKE * -in.dive * speed;
        double ease = in.slowFalling ? 0.5 : 1;
        loss *= ease;
        if (roll > 0) loss += ROLL_COST / ROLL;

        // looking level or up: the path that would bring the speed to what the look asks for, no higher than the look
        double ask = wanted(t, pitch), accel = (ask - speed) / 0.7;
        double v = Math.max(speed, 1);
        double sine = clamp(-(speed * accel / G + loss - mush(speed) * ease) / v, -0.95, 0.95);
        // short of flying speed the nose drops on its own until it is back; held level it would crawl along sinking
        double dip = 12 + 33 * clamp((ask - speed) / 3, 0, 1);
        double low = -Math.toRadians(speed < t.slow ? Math.max(dip, 25) : dip), high = Math.toRadians(Math.max(0, -pitch));
        double aim = clamp(Math.asin(sine), low, high);
        if (pitch > 0) aim = Math.min(aim, -down(pitch, swift * smooth((SKIM * 2.4 - air.under) / SKIM)));
        // fast and low it follows the land; slow, braking or looking right down it lands
        if (air.clear > aim && in.dive >= 0) aim += (air.clear - aim) * swift * (1 - smooth((pitch - 50) / 20));
        // the wing has weight: the path bends in and out of a swoop, and bending it hard costs a little
        bending += (PULL * PULL * (aim - path) - 2 * PULL * bending) * DT;
        bending = clamp(bending, -2.6, 2.6);
        path += bending * DT;
        loss += 0.022 * speed * Math.abs(bending) * (speed / t.dive);

        // braked down to a crawl it comes down like a parachute, onto the spot under it
        double settle = in.dive < 0 ? -in.dive * SETTLE * (1 - smooth((speed - t.slow) / (t.cruise - t.slow))) * ease : 0;
        vertical = speed * Math.sin(path) - mush(speed) * ease - settle;
        speed = Math.sqrt(Math.max(0, speed * speed - 2 * G * DT * (vertical + loss + settle)));
        double mean = (before + speed) / 2;
        // the top speed holds whatever was carried in
        if (speed > t.dive * 1.15) speed = t.dive * 1.15;

        // rising air fills the cloth as it opens; after that it comes and goes gently
        if (air.up > 1 && time <= UNFOLD + CATCH) lifted = true;
        double give = lifted && time <= LIFTED ? 1.5 : LIFT_STEP;
        lift += clamp(air.up - lift, -give, give);
        thrown += (owed - thrown) * 0.35;
        owed = Math.max(0, owed - thrown * DT);
        double yaw = Math.toRadians(heading), flat = mean * Math.cos(path);
        double gx = -Math.sin(yaw) * flat - Math.cos(yaw) * slip, gz = Math.cos(yaw) * flat - Math.sin(yaw) * slip, gy = vertical + lift + thrown;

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
        double want = clamp(off * 4.2, -max, max);
        turning += clamp(want - turning, -600 * DT, 600 * DT);
        heading = wrap(heading + turning * DT);
    }

    /** Slower when fast, but never a bus. */
    static double maxTurn(Tuning t, double v) {
        return t.turn * clamp(Math.sqrt(t.cruise / Math.max(v, 1)), 0.5, 1.2);
    }

    /** Moves a barrel roll on; returns how fast it slips to the right. */
    private double rolling() {
        rest = Math.max(0, rest - DT);
        if (roll <= 0) return 0;
        double wave = Math.sin(Math.PI * Math.min(1, roll + DT / ROLL / 2));
        roll += DT / ROLL;
        if (roll >= 1) {
            roll = 0;
            rest = ROLL_REST;
        }
        return rollSide * SLIP * wave * wave;
    }

    /** Lean of the wing into the turn, degrees, right is positive: more the faster it goes round. */
    public double bank(Tuning t) {
        return clamp(Math.toDegrees(Math.atan(Math.toRadians(turning) * speed / 22 * (10 / t.cruise))), -55, 55);
    }

    /** What the pull of a turn or a swoop weighs, against the game's own weight of 1. */
    public double load() {
        return speed * Math.hypot(bending, Math.toRadians(turning)) / 20;
    }

    /** True once the fall is caught. */
    public boolean caught() {
        return time * rush >= UNFOLD + CATCH;
    }

    /** Scraped along a wall: goes on along it, with a little less. */
    public void scraped(double along, double kept) {
        speed *= 1 - 0.35 * (1 - clamp(kept, 0, 1));
        heading = along;
        turning *= 0.5;
    }

    /** Touched land or water in passing: skips off it. */
    public void skipped() {
        speed *= 0.95;
        path = Math.max(path, 0.05);
        bending = Math.max(bending, 0);
    }

    /** Went up over a ledge: that height is paid with speed. */
    public void hopped(double up) {
        speed = Math.sqrt(Math.max(STALL * STALL, speed * speed - 2 * G * up));
        path = Math.max(path, 0);
        bending = Math.max(bending, 0);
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
