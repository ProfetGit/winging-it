package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.fx.Light;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Painted pictures that play once and are gone ({@code dev/art/wake.lua}): lying flat on water, pixel on pixel with
 * the world, or upright and square to the eye. Solid pixels lit by the world, so night and shader packs treat them
 * like anything else; they thin out by their frames, never by turning see-through.
 */
final class Puffs {
    enum Sheet {
        FOAM(24, 24, 16, 6, 16, true), SPLASH(64, 64, 16, 2, 16, true),
        SPRAY(32, 20, 12, 3, 32, false), SPRAY_BIG(60, 36, 14, 3, 32, false),
        DUST(30, 16, 12, 4, 32, false), DUST_BIG(46, 24, 14, 3, 32, false),
        BLADES(10, 10, 8, 4, 32, false);

        final int w, h, frames, shapes;
        /** Blocks a picture is wide and high. */
        final float wide, high;
        final boolean flat;
        final Identifier art = WingingIt.id("textures/misc/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        private final List<Puff> all = new ArrayList<>();

        Sheet(int w, int h, int frames, int shapes, int dense, boolean flat) {
            this.w = w;
            this.h = h;
            this.frames = frames;
            this.shapes = shapes;
            this.wide = (float) w / dense;
            this.high = (float) h / dense;
            this.flat = flat;
        }
    }

    /** Most of one kind at once; the oldest go first. */
    private static final int MOST = 700;
    /** Closer to the eye than this nothing is drawn, and up to twice as far it is already thinning out. */
    private static final double NEAR = 1.5;
    private static final RandomSource RANDOM = RandomSource.create();
    private static int count;

    private Puffs() {}

    static final class Puff {
        private final Sheet sheet;
        private Vec3 at, was;
        private Vec3 speed;
        /** The way it leans as the flyer sees it: pictures drift towards this. */
        private final Vec3 lean;
        private final int shape, turn, life, light, colour, rim, serial;
        private double drag = 0.93, fall, start, late;
        private int age;

        private Puff(Sheet sheet, Vec3 at, Vec3 speed, Vec3 lean, int life, int light, int colour, int rim) {
            this.sheet = sheet;
            this.at = this.was = at;
            this.speed = speed;
            this.lean = lean;
            this.life = Math.max(2, life);
            this.light = light;
            this.colour = colour;
            this.rim = rim;
            this.shape = RANDOM.nextInt(sheet.shapes);
            // flat pictures run along the way of the flight, as near as four turns get
            this.turn = RANDOM.nextInt(2) * 2 + (Math.abs(lean.x) > Math.abs(lean.z) ? 1 : 0);
            this.serial = count++;
        }

        Puff drag(double keep) {
            drag = keep;
            return this;
        }

        Puff fall(double by) {
            fall = by;
            return this;
        }

        /** Its first pictures are left out, up to this share of them: not everything is born fresh and whole. */
        Puff start(double share) {
            start = share;
            return this;
        }

        /** Born this far into the tick, 0 to 1: a trail grows with the flyer instead of a tick's length at a time. */
        Puff late(double by) {
            late = by;
            was = at.subtract(speed.scale(by));
            at = was.add(speed);
            return this;
        }

        private float age(float partial) {
            return (float) (age + partial - late);
        }

        private boolean gone() {
            was = at;
            at = at.add(speed);
            speed = new Vec3(speed.x * drag, speed.y * drag - fall, speed.z * drag);
            return ++age >= life;
        }
    }

    /** {@code colour} tints it; {@code rim} is the tint of a flat picture's thin edge. */
    static Puff add(ClientLevel level, Sheet sheet, Vec3 at, Vec3 speed, Vec3 lean, int life, int colour, int rim) {
        Puff p = new Puff(sheet, at, speed, lean, life, Light.at(level, BlockPos.containing(at.x, at.y + 0.15, at.z)), colour, rim);
        if (sheet.all.size() >= MOST) sheet.all.remove(0);
        sheet.all.add(p);
        return p;
    }

    static int alive() {
        int n = 0;
        for (Sheet s : Sheet.values()) n += s.all.size();
        return n;
    }

    static void tick() {
        for (Sheet s : Sheet.values()) s.all.removeIf(Puff::gone);
    }

    static void clear() {
        for (Sheet s : Sheet.values()) s.all.clear();
    }

    static void submit(Draw d, Vec3 cam, float partial) {
        for (Sheet s : Sheet.values()) {
            if (s.all.isEmpty()) continue;
            d.cutout(s.art, out -> {
                float[] c = new float[20];
                for (Puff p : s.all) {
                    if (p.age(partial) < 0) continue;
                    if (s.flat) flat(out, p, cam, partial, c);
                    else upright(out, p, cam, partial, c);
                }
            });
        }
    }

    private static int frame(Puff p, double dist, float partial) {
        double t = p.start + (1 - p.start) * p.age(partial) / p.life;
        if (p.sheet == Sheet.BLADES) return (int) (p.age(partial) * 0.8 + p.serial) % p.sheet.frames;
        // what comes close to the eye thins out before it could fill the view
        t += 0.75 * Mth.clamp(2 - dist / NEAR, 0, 1);
        return Math.min(p.sheet.frames - 1, (int) (t * p.sheet.frames));
    }

    private static void flat(Draw.Quads out, Puff p, Vec3 cam, float partial, float[] c) {
        Sheet s = p.sheet;
        double x = Math.round(Mth.lerp(partial, p.was.x, p.at.x) * 16) / 16.0 - cam.x, z = Math.round(Mth.lerp(partial, p.was.z, p.at.z) * 16) / 16.0 - cam.z;
        // they overlap: each lies a hair higher than the last
        double y = p.at.y + 0.02 + p.serial % 12 * 0.0012 - cam.y;
        double dist = Math.sqrt(x * x + y * y + z * z);
        if (dist < 0.4 || y > 0) return;
        int f = frame(p, dist * 2, partial);
        float age = Math.min(1, p.age(partial) / p.life), sunk = 1 - 0.45f * age * age;
        for (int layer = 0; layer < 2; layer++) {
            float u0 = (float) f / s.frames, u1 = (f + 1f) / s.frames, rows = s.shapes * 2, v0 = (p.shape * 2 + layer) / rows, v1 = (p.shape * 2 + layer + 1) / rows;
            for (int k = 0; k < 4; k++) {
                // wound to face up: the game darkens the back of a picture
                int q = k + p.turn & 3, i = (3 - k) * 5;
                c[i] = (float) x + (k == 0 || k == 3 ? -0.5f : 0.5f) * s.wide;
                c[i + 1] = (float) y;
                c[i + 2] = (float) z + (k < 2 ? -0.5f : 0.5f) * s.high;
                c[i + 3] = q == 0 || q == 3 ? u0 : u1;
                c[i + 4] = q < 2 ? v0 : v1;
            }
            // foam sinks back into the water it came from
            out.quad(c, layer == 0 ? blend(p.rim, p.colour, sunk) : p.rim, p.light, 0, 1, 0);
        }
    }

    private static void upright(Draw.Quads out, Puff p, Vec3 cam, float partial, float[] c) {
        Sheet s = p.sheet;
        Vec3 here = p.was.lerp(p.at, partial).subtract(cam);
        double dist = here.length(), level = here.horizontalDistance();
        if (dist < NEAR || level < 1e-3) return;
        Vec3 right = new Vec3(-here.z / level, 0, here.x / level), up = right.cross(here).scale(1 / dist);
        if (up.y < 0) up = up.scale(-1);
        boolean mirror = p.lean.dot(right) < 0;
        int f = frame(p, dist, partial);
        float u0 = (float) f / s.frames, u1 = (f + 1f) / s.frames, v0 = (float) p.shape / s.shapes, v1 = (p.shape + 1f) / s.shapes;
        // a picture starts at its foot and leans away from it; a blade turns round its middle
        boolean blade = s == Sheet.BLADES;
        double foot = blade ? 0.5 : s == Sheet.SPRAY || s == Sheet.SPRAY_BIG ? 0.08 : 0.2, sunk = blade ? 0.5 : 0.03;
        Vec3 along = mirror ? right.scale(-1) : right;
        for (int k = 0; k < 4; k++) {
            boolean far = k == 1 || k == 2, top = k < 2;
            // the game darkens the back of a picture: mirrored or not, the corners run so that its face is towards the eye
            int i = (mirror ? k : 3 - k) * 5;
            double a = ((far ? 1 : 0) - foot) * s.wide, b = ((top ? 1 : 0) - sunk) * s.high;
            c[i] = (float) (here.x + along.x * a + up.x * b);
            c[i + 1] = (float) (here.y + along.y * a + up.y * b);
            c[i + 2] = (float) (here.z + along.z * a + up.z * b);
            c[i + 3] = far ? u1 : u0;
            c[i + 4] = top ? v0 : v1;
        }
        out.quad(c, p.colour, p.light, 0, 1, 0);
    }

    static int blend(int from, int to, float by) {
        int out = 0xFF000000;
        for (int sh = 0; sh <= 16; sh += 8) out |= Math.round(Mth.lerp(by, from >> sh & 255, to >> sh & 255)) << sh;
        return out;
    }

    static boolean chance(double p) {
        return RANDOM.nextDouble() < p;
    }

    static double between(double a, double b) {
        return a + (b - a) * RANDOM.nextDouble();
    }
}
