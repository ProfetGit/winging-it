package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.fx.Light;
import io.github.profetgit.wingingit.wind.Fires;
import io.github.profetgit.wingingit.wind.Sky;
import io.github.profetgit.wingingit.wind.Wind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The wind you can see while a glider is in your hand or over your head: long drawn strokes that ride the air. Each one
 * is a single piece of pixel art laid along the way the air takes there, so it runs level over flat land, streams up a
 * cliff the wind blows against, and winds up over a campfire. Rising air has more of them.
 */
public final class WindLines {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Blocks between the points of a path. */
    private static final double STEP = 0.5;
    /** The drawn strokes: wind_line.png holds {@link #FRAMES} rows of a long one, wind_line_short.png of a short one. */
    private static final int FRAMES = 4, TALL = 9, LONG = 96, SHORT = 48;
    private static final Identifier LONG_ART = WingingIt.id("textures/misc/wind_line.png"), SHORT_ART = WingingIt.id("textures/misc/wind_line_short.png");
    private static final int FADE_IN = 8, FADE_OUT = 14;

    private static final class Line {
        Vec3[] path;
        /** Blocks a tick, ticks lived, frame it starts on, how much the air rises along it (-1..1). */
        double speed, rise;
        int age, frame;
        boolean brief, flipped;
        float shade = 1, shadeO = 1;

        double end() {
            return (path.length - 1) * STEP;
        }

        /** Rising air is drawn bigger and more solid than wind that only passes by. */
        double strong() {
            return Math.clamp(rise / 2.5, 0, 1);
        }

        double length(double pixel) {
            return (brief ? SHORT : LONG) * pixel;
        }
    }

    private static final List<Line> LINES = new ArrayList<>();
    private static final Fires FIRES = new Fires();
    private static int columns;

    private WindLines() {}

    public static void clear() {
        LINES.clear();
    }

    public static int count() {
        return LINES.size();
    }

    /** Tests: the mean climb of the lines near a point, as a share of their length. */
    public static double slope(Vec3 at, double range) {
        double sum = 0;
        int n = 0;
        for (Line l : LINES) {
            Vec3 a = l.path[0], b = l.path[l.path.length - 1];
            if (a.distanceTo(at) > range) continue;
            sum += (b.y - a.y) / l.end();
            n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        LINES.removeIf(l -> ++l.age * l.speed >= l.end() + l.length(pixel(l)));
        Config.Lines cfg = Config.get().lines;
        if (!ClientSky.known() || cfg.count == 0 || !(Glide.held(p) || Glide.of(p).open())) {
            // those in the air blow out
            LINES.removeIf(l -> RANDOM.nextInt(8) == 0);
            return;
        }
        Sky sky = ClientSky.of(level);
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        for (Line l : LINES) {
            l.shadeO = l.shade;
            if ((l.age + l.frame) % 10 == 0) l.shade = shade(level, at(l.path, l.age * l.speed));
        }
        for (Fires.Fire f : FIRES.near(level, eye.x, eye.z, (int) Math.min(cfg.range, 48))) {
            Vec3 fire = new Vec3(f.x(), f.y(), f.z());
            if (LINES.size() >= cfg.count || eye.distanceTo(fire) >= cfg.range || RANDOM.nextInt(6) != 0) continue;
            int here = 0;
            for (Line l : LINES) if (l.brief && l.path[0].distanceToSqr(fire) < 25) here++;
            if (here < 6) column(level, sky, f);
        }
        for (int i = 0; i < 4 && LINES.size() < cfg.count * 0.8; i++) spawn(level, sky, eye, mc.gameRenderer.mainCamera().yRot(), cfg.range);
    }

    private static double pixel(Line l) {
        return Config.get().lines.size / 16 * (l.brief ? 0.8 : 0.8 + 0.6 * l.strong());
    }

    private static void spawn(ClientLevel level, Sky sky, Vec3 eye, float yaw, double range) {
        Wind.Now wind = sky.wind();
        if (wind.strength() <= 0) return;
        // mostly where the player looks, evenly over the ground
        double look = Math.toRadians(yaw + 90 + (RANDOM.nextInt(4) == 0 ? RANDOM.nextDouble() * 360 : (RANDOM.nextDouble() - 0.5) * 110));
        double far = 5 + (range - 5) * Math.sqrt(RANDOM.nextDouble());
        double x = eye.x + Math.cos(look) * far, z = eye.z + Math.sin(look) * far;
        double ground = sky.height(x, z);
        if (Double.isNaN(ground)) return;
        double low = ground + 1.5, high = Math.max(ground + 9, eye.y + 14);
        double y = Math.clamp(eye.y - 16 + RANDOM.nextDouble() * 30, low, high);
        if (RANDOM.nextInt(3) == 0) y = low + RANDOM.nextDouble() * Math.max(1, Math.min(20, high - low));
        double lift = sky.ridge(x, y, z);
        if (RANDOM.nextDouble() > 0.12 + 0.6 * Math.max(0, lift)) return;
        // it starts upwind, so the middle of it passes the spot that was picked
        double back = 5 + RANDOM.nextDouble() * 4;
        x -= wind.x() * back;
        z -= wind.z() * back;
        List<Vec3> path = stream(level, sky, wind, x, Math.max(y - Math.max(0, lift) * 1.5, sky.height(x, z) + 1.2), z, 16 + (int) (Math.max(0, lift) * 4) + RANDOM.nextInt(8));
        if (path.size() < 14) return;
        Line l = new Line();
        l.path = path.toArray(Vec3[]::new);
        l.rise = lift;
        l.speed = (4 + wind.strength() * 0.9 + Math.max(0, lift) * 0.8) / 20 * (0.85 + RANDOM.nextDouble() * 0.3);
        add(level, l);
    }

    /** The way the air takes from a point: along the wind, up with the lift, and up over ground that stands in its way. */
    private static List<Vec3> stream(ClientLevel level, Sky sky, Wind.Now wind, double x, double y, double z, int points) {
        List<Vec3> out = new ArrayList<>(points + 1);
        double climb = 0;
        double wave = RANDOM.nextDouble() * 6.28;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= points; i++) {
            p.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
            if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4) || !level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                || !level.getFluidState(p).isEmpty() || y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) - 1) break;
            out.add(new Vec3(x, y, z));
            double want = Math.atan2(sky.ridge(x, y, z), Math.max(2, wind.strength() * 0.8));
            // ground ahead: bend up early enough to clear it
            for (int ahead = 2; ahead <= 8; ahead += 3) {
                double h = sky.height(x + wind.x() * ahead, z + wind.z() * ahead);
                if (!Double.isNaN(h)) want = Math.max(want, Math.atan2(h + 1.4 - y, ahead));
            }
            want = Math.min(want, 1.45);
            climb += Mth.clamp(want - climb, -0.10, 0.22);
            double flat = Math.cos(climb) * STEP;
            x += wind.x() * flat;
            z += wind.z() * flat;
            y += Math.sin(climb) * STEP + 0.02 * Math.sin(i * 0.45 + wave);
        }
        return out;
    }

    /** A stroke winding up over a campfire, as high as the fire lifts. */
    private static void column(ClientLevel level, Sky sky, Fires.Fire f) {
        double tall = (f.hay() ? sky.rules().lift.hayHeight : sky.rules().lift.fireHeight) * (0.75 + RANDOM.nextDouble() * 0.25);
        // round the fire by the golden angle, so they never crowd one side
        double angle = 2.4 * (columns++ % 1000), radius = 1.3 + RANDOM.nextDouble() * 0.7, turn = 0.075 + RANDOM.nextDouble() * 0.03;
        Wind.Now wind = sky.wind();
        double lean = Math.min(0.12, wind.strength() * 0.012);
        List<Vec3> path = new ArrayList<>();
        double y = f.y() + 0.5 + RANDOM.nextDouble() * 1.5;
        Vec3 last = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (y < f.y() + tall) {
            double up = y - f.y(), r = radius * (0.75 + 0.03 * up);
            Vec3 at = new Vec3(f.x() + Math.cos(angle) * r + wind.x() * lean * up, y, f.z() + Math.sin(angle) * r + wind.z() * lean * up);
            p.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            // steps of equal length along the turn
            if (last == null || at.distanceTo(last) >= STEP) path.add(last = at);
            y += 0.1;
            angle += turn * 0.4;
        }
        if (path.size() < 10) return;
        Line l = new Line();
        l.path = path.toArray(Vec3[]::new);
        l.brief = true;
        l.rise = 4;
        l.speed = (3.6 + RANDOM.nextDouble()) / 20;
        add(level, l);
    }

    private static void add(ClientLevel level, Line l) {
        l.frame = RANDOM.nextInt(64);
        l.shade = l.shadeO = shade(level, l.path[0]);
        LINES.add(l);
    }

    /** White by day, a little dimmer at night, and never dark: no shadow, unlit block or shader pack turns a line grey. */
    private static float shade(ClientLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        int light = Light.at(level, p), lamp = LightCoordsUtil.block(light);
        // fresh land may not have its light yet: under the open sky it is as bright as the sky
        int open = at.y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) ? 15 : LightCoordsUtil.sky(light);
        return Math.min(1, 0.62f + 0.4f * Math.max(Math.max(0, open - level.getSkyDarken()), lamp) / 15f);
    }

    static void submit(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        if (LINES.isEmpty() || mc.level == null) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        for (int kind = 0; kind < 2; kind++) {
            boolean brief = kind == 1;
            d.glow(brief ? SHORT_ART : LONG_ART, out -> {
                for (Line l : LINES) if (l.brief == brief) draw(out, l, cam, partial);
            });
        }
    }

    /**
     * The stroke is a strip along its path. It turns only about its own length to face the eye, so it stays put in the
     * world when the head turns; the drawn top edge is always the upper one.
     */
    private static void draw(Draw.Quads out, Line l, Vec3 cam, float partial) {
        Config.Lines cfg = Config.get().lines;
        double pixel = pixel(l), length = l.length(pixel), time = l.age + partial;
        double head = time * l.speed, tail = head - length;
        double from = Math.max(0, tail), to = Math.min(l.end(), head);
        if (to - from < pixel) return;
        double life = (l.end() + length) / l.speed;
        double fade = Math.min(1, Math.min(time / FADE_IN, (life - time) / FADE_OUT));
        if (fade <= 0) return;
        int n = Math.max(1, (int) Math.ceil((to - from) / (l.brief ? STEP / 3 : STEP)));
        float shade = Mth.lerp(partial, l.shadeO, l.shade);
        // the drawing changes with the stroke's own travel, one step at a time like any vanilla sprite
        float v0 = Math.floorMod(l.frame + (int) (time / 5), FRAMES) * TALL / (float) (FRAMES * TALL), v1 = v0 + 1f / FRAMES;
        Vec3[] top = new Vec3[n + 1], bottom = new Vec3[n + 1];
        float[] a = new float[n + 1], u = new float[n + 1];
        // which side is up is settled once for the whole stroke, and kept while it stands nearly upright
        double mid = (from + to) / 2, lean = side(l, mid, cam).y;
        if (Math.abs(lean) > 0.25 || time <= 2) l.flipped = lean < 0;
        for (int i = 0; i <= n; i++) {
            double s = from + (to - from) * i / n;
            Vec3 at = at(l.path, s).subtract(cam), across = side(l, s, cam);
            double dist = at.length();
            if (l.flipped) across = across.scale(-1);
            across = across.scale(TALL * pixel / 2);
            top[i] = at.add(across);
            bottom[i] = at.subtract(across);
            u[i] = (float) Mth.clamp((s - tail) / length, 0, 1);
            // gone before it reaches the face, thin air at the far end, no hard cut where a path starts or stops
            double near = Mth.clamp((dist - 2.5) / 4, 0, 1), deep = Mth.clamp((cfg.range + 6 - dist) / 10, 0, 1);
            double ends = Math.min(1, Math.min(s / 1.5 + (tail > 0 ? 1 : 0), (l.end() - s) / 2.0 + (head < l.end() ? 1 : 0)));
            a[i] = (float) (cfg.alpha * (l.brief ? 1 : 0.6 + 0.4 * l.strong()) * fade * near * deep * Math.max(0, ends));
        }
        for (int i = 0; i < n; i++) {
            // always the same side out: the back of this type is shaded dark
            Vec3 out3 = top[i + 1].subtract(top[i]).cross(bottom[i].subtract(top[i]));
            boolean away = out3.dot(top[i]) > 0;
            int first = away ? i + 1 : i, second = away ? i : i + 1;
            corner(out, top[second], u[second], v0, a[second], shade);
            corner(out, top[first], u[first], v0, a[first], shade);
            corner(out, bottom[first], u[first], v1, a[first], shade);
            corner(out, bottom[second], u[second], v1, a[second], shade);
        }
    }

    /** Across the stroke at a spot, square to the eye. */
    private static Vec3 side(Line l, double s, Vec3 cam) {
        Vec3 v = at(l.path, s + 0.3).subtract(at(l.path, s - 0.3)).cross(at(l.path, s).subtract(cam));
        double w = v.length();
        return w < 1e-6 ? new Vec3(0, 1, 0) : v.scale(1 / w);
    }

    private static void corner(Draw.Quads out, Vec3 p, float u, float v, float a, float shade) {
        // this type shades by the normal: straight down is its brightest side
        out.corner((float) p.x, (float) p.y, (float) p.z, u, v, ARGB.colorFromFloat(a, shade, shade, Math.min(1, shade * 1.04f)), 0xF000F0, 0, -1, 0);
    }

    /** A smooth curve through the points of the path. */
    private static Vec3 at(Vec3[] path, double s) {
        double k = Math.clamp(s / STEP, 0, path.length - 1.0001);
        int i = (int) k;
        double t = k - i;
        Vec3 a = path[Math.max(0, i - 1)], b = path[i], c = path[i + 1], d = path[Math.min(path.length - 1, i + 2)];
        return new Vec3(curve(a.x, b.x, c.x, d.x, t), curve(a.y, b.y, c.y, d.y, t), curve(a.z, b.z, c.z, d.z, t));
    }

    private static double curve(double a, double b, double c, double d, double t) {
        return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }
}
