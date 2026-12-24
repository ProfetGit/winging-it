package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.fx.Light;
import io.github.profetgit.wingingit.wind.Fires;
import io.github.profetgit.wingingit.wind.Heat;
import io.github.profetgit.wingingit.wind.Lift;
import io.github.profetgit.wingingit.wind.Thermals;
import io.github.profetgit.wingingit.wind.Sky;
import io.github.profetgit.wingingit.wind.Wind;
import java.util.ArrayList;
import java.util.Comparator;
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
import org.jspecify.annotations.Nullable;

/**
 * The wind you can see while a glider is in your hand or over your head: long drawn strokes that ride the air. Each one
 * is a single piece of pixel art laid along the way the air takes there, so it runs level over flat land, streams up a
 * cliff the wind blows against, and winds up over a campfire or lava. Rising air has more of them; a column of warm air
 * has a few slow ones turning up it, drawn bigger the further off it is. A storm brings more and faster ones.
 */
public final class WindLines {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Blocks between the points of a path. */
    private static final double STEP = 0.5;
    /** The drawn strokes: wind_line.png holds {@link #FRAMES} rows of a long one, wind_line_short.png of a short one. */
    private static final int FRAMES = 4, TALL = 9, LONG = 96, SHORT = 48;
    private static final Identifier LONG_ART = WingingIt.id("textures/misc/wind_line.png"), SHORT_ART = WingingIt.id("textures/misc/wind_line_short.png");
    private static final int FADE_IN = 8, FADE_OUT = 14;
    /** Strokes a column of warm air has. All columns together have their own share of lines, so near wind never uses it up. */
    private static final int PER_COLUMN = 12;
    /** The same for the column you are in, where most of them would be behind you. */
    private static final int AROUND = 18;
    /** Hot places remembered, and places looked at each tick. */
    private static final int SPOTS = 32, LOOKS = 4;

    private static final class Line {
        Vec3[] path;
        /** Blocks a tick, ticks lived, frame it starts on, how much the air rises along it (-1..1). */
        double speed, rise;
        int age, frame;
        /** Blocks its front has gone along the path, and went in the last tick: gusts push it on. */
        double travel, step;
        /** Over hot blocks. */
        boolean heat;
        /** How stormy it was when it came up: a gale's strokes are bigger and more solid. */
        double gale;
        /** Turning up a column of warm air: its foot, the size of a drawn pixel and how strong the column is. */
        Thermals.@Nullable Column column;
        double pixel, pixelO;
        float weight = 1, weightO = 1;
        boolean brief, flipped;
        float shade = 1, shadeO = 1;

        double end() {
            return (path.length - 1) * STEP;
        }

        /** Rising air is drawn bigger and more solid than wind that only passes by. */
        double strong() {
            return Math.clamp(Math.max(rise / 2.5, gale), 0, 1);
        }

        double length(double pixel) {
            return (brief ? SHORT : LONG) * pixel;
        }
    }

    private static final List<Line> LINES = new ArrayList<>();
    private static final Fires FIRES = new Fires();
    private static int columns;
    private static final List<Vec3> HOT = new ArrayList<>();
    private static @Nullable Sky last;

    private WindLines() {}

    public static void clear() {
        LINES.clear();
        HOT.clear();
    }

    public static int count() {
        return LINES.size();
    }

    /** Tests: the strokes turning up warm air, and the ones over hot blocks. */
    public static int warm() {
        return (int) LINES.stream().filter(l -> l.column != null).count();
    }

    public static int heat() {
        return (int) LINES.stream().filter(l -> l.heat).count();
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
        double gust = LINES.isEmpty() || level == null || !ClientSky.known() ? 0 : ClientSky.of(level).gust();
        LINES.removeIf(l -> {
            l.age++;
            l.step = l.speed * (1 + 0.5 * gust);
            l.travel += l.step;
            return l.travel >= l.end() + l.length(pixel(l));
        });
        Config.Lines cfg = Config.get().lines;
        if (!ClientSky.known() || cfg.count == 0 || !(Glide.held(p) || Glide.of(p).open())) {
            // those in the air blow out
            LINES.removeIf(l -> RANDOM.nextInt(8) == 0);
            return;
        }
        Sky sky = ClientSky.of(level);
        if (sky != last) clear();
        last = sky;
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        for (Line l : LINES) {
            l.shadeO = l.shade;
            if ((l.age + l.frame) % 10 == 0) l.shade = shade(level, at(l.path, l.travel));
        }
        for (Fires.Fire f : FIRES.near(level, eye.x, eye.z, (int) Math.min(cfg.range, 48))) {
            Vec3 fire = new Vec3(f.x(), f.y(), f.z());
            if (LINES.size() - warm() >= cfg.count || eye.distanceTo(fire) >= cfg.range || RANDOM.nextInt(6) != 0) continue;
            int here = 0;
            for (Line l : LINES) if (l.brief && l.column == null && l.path[0].distanceToSqr(fire) < 25) here++;
            if (here < 6) column(level, sky, f);
        }
        warmAir(level, sky, eye, cfg.count * 4 / 5);
        hotAir(level, sky, eye, cfg);
        double storm = Math.min(1, (level.getRainLevel(1) + level.getThunderLevel(1)) / 2);
        if (!level.canHaveWeather()) storm = 0;
        int blowing = LINES.size() - warm();
        for (int i = 0; i < 4 + (int) (10 * storm) && blowing + i < cfg.count * (0.8 + 0.7 * storm); i++)
            spawn(level, sky, eye, mc.gameRenderer.mainCamera().yRot(), cfg.range, storm);
    }

    /** How far off a column of warm air is shown. */
    private static double far() {
        return Math.min(192, Config.get().lines.range * 3);
    }

    /** A few slow strokes turning up each column of warm air in sight, the nearest first. */
    private static void warmAir(ClientLevel level, Sky sky, Vec3 eye, int most) {
        double warmth = sky.warmth(), far = far();
        long t = level.getGameTime();
        List<Thermals.Column> near = warmth > 0 ? sky.columns(eye.x, eye.z, far, 1) : new ArrayList<>();
        near.sort(Comparator.comparingDouble(c -> Math.hypot(c.x() - eye.x, c.z() - eye.z)));
        for (Line l : LINES) {
            if (l.column == null) continue;
            l.weightO = l.weight;
            l.weight = (float) (warmth * l.column.life(t));
            l.pixelO = l.pixel;
            l.pixel += (farPixel(l.column, eye) - l.pixel) * 0.1;
        }
        LINES.removeIf(l -> l.column != null && l.weight <= 0 && l.weightO <= 0);
        for (Thermals.Column c : near) {
            float weight = (float) (warmth * c.life(t));
            if (weight <= 0 || warm() >= most || Math.hypot(c.x() - eye.x, c.z() - eye.z) > far) continue;
            int here = 0;
            for (Line l : LINES) if (l.column != null && l.column.x() == c.x() && l.column.z() == c.z()) here++;
            boolean inside = off(sky, c, eye) < c.radius() * 1.5;
            if (here < (inside ? AROUND : PER_COLUMN) && RANDOM.nextInt(here < 6 ? 3 : inside ? 4 : 8) == 0) turning(level, sky, eye, c, weight, here < 6);
        }
    }

    private static double farPixel(Thermals.Column c, Vec3 eye) {
        return Config.get().lines.size / 16 * Math.clamp(Math.hypot(c.x() - eye.x, c.z() - eye.z) / 18, 1.8, 7);
    }

    /** How far the eye is from the middle of a column, which leans downwind higher up. */
    private static double off(Sky sky, Thermals.Column c, Vec3 eye) {
        Wind.Now wind = sky.steady();
        double lean = c.lean(wind, eye.y);
        return Math.hypot(c.x() + wind.x() * lean - eye.x, c.z() + wind.z() * lean - eye.z);
    }

    /** One stroke winding up a stretch of a column, leaning downwind with it. */
    private static void turning(ClientLevel level, Sky sky, Vec3 eye, Thermals.Column c, float weight, boolean underway) {
        double top = c.top(sky.rules().lift), span = 16 + RANDOM.nextDouble() * 8;
        // by the golden ratio up the column and by the golden angle round it, so they never bunch
        int k = columns++ % 1000;
        double low = c.ground() + 1, high = Math.max(low + 1, top - span - 1);
        // in or near a column most of them pass where the eye is
        if (k % 4 != 0 && off(sky, c, eye) < 40) {
            low = Math.clamp(eye.y - 22, low, high - 1);
            high = Math.clamp(eye.y + 14, low + 1, high);
        }
        boolean inside = off(sky, c, eye) < c.radius() * 1.5;
        // round the one you are in they climb about as fast as you do: level with the eye, wide enough to stay in view
        if (inside) {
            low = Math.clamp(eye.y - 9, c.ground() + 1, Math.max(c.ground() + 2, top - 8));
            high = low + 12;
        }
        double y = low + (k * 0.618034 % 1) * (high - low);
        double end = Math.min(top, y + span), angle = 2.4 * k, radius = c.radius() * (inside ? 1.05 : 0.6) + c.radius() * 0.25 * RANDOM.nextDouble();
        Wind.Now wind = sky.steady();
        List<Vec3> path = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (; y < end; y += STEP * 0.45) {
            double lean = c.lean(wind, y);
            Vec3 at = new Vec3(c.x() + Math.cos(angle) * radius + wind.x() * lean, y, c.z() + Math.sin(angle) * radius + wind.z() * lean);
            p.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            path.add(at);
            angle += STEP * 0.89 / radius;
        }
        if (path.size() < 20) return;
        Line l = new Line();
        l.path = path.toArray(Vec3[]::new);
        l.brief = true;
        l.rise = 3;
        l.column = c;
        l.weight = l.weightO = weight;
        l.pixel = l.pixelO = farPixel(c, eye);
        l.speed = (3.5 + RANDOM.nextDouble()) / 20;
        // the first ones of a column start part of the way up, so it isn't bare
        if (underway) l.travel = RANDOM.nextDouble() * l.end() * 0.7;
        add(level, l);
    }

    /** Short rising strokes over lava, magma and fire, like the ones over a campfire. */
    private static void hotAir(ClientLevel level, Sky sky, Vec3 eye, Config.Lines cfg) {
        Lift.Tuning t = sky.rules().lift;
        double range = Math.min(cfg.range, 40);
        for (int i = 0; i < LOOKS; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2, far = 2 + range * Math.sqrt(RANDOM.nextDouble());
            int sx = Mth.floor((eye.x + Math.cos(angle) * far) / Heat.SQUARE), sz = Mth.floor((eye.z + Math.sin(angle) * far) / Heat.SQUARE);
            // the slice the eye is in and the one three below, which between them reach far down
            int band = Math.floorDiv(Mth.floor(eye.y), Heat.BAND) - (i % 2) * 3;
            for (Heat.Surface s : sky.heat.square(t, sx, band, sz)) {
                Vec3 spot = new Vec3((sx + 0.5) * Heat.SQUARE, s.top(), (sz + 0.5) * Heat.SQUARE);
                if (HOT.contains(spot)) continue;
                if (HOT.size() >= SPOTS) HOT.remove(RANDOM.nextInt(HOT.size()));
                HOT.add(spot);
            }
        }
        HOT.removeIf(s -> Math.hypot(s.x - eye.x, s.z - eye.z) > range + 8);
        if (HOT.isEmpty() || LINES.size() - warm() >= cfg.count || heat() >= cfg.count / 3 || RANDOM.nextInt(3) != 0) return;
        Vec3 spot = HOT.get(RANDOM.nextInt(HOT.size()));
        for (Line l : LINES) if (l.heat && l.path[0].distanceToSqr(spot) < 10) return;
        Heat.Surface surface = null;
        for (Heat.Surface s : sky.heat.square(t, Mth.floor(spot.x / Heat.SQUARE), Math.floorDiv(Mth.floor(spot.y), Heat.BAND), Mth.floor(spot.z / Heat.SQUARE)))
            if (s.top() == spot.y) surface = s;
        if (surface == null) {
            HOT.remove(spot);
            return;
        }
        double tall = (surface.lake() ? t.lakeHeight * 0.6 : t.hotHeight) * (0.65 + RANDOM.nextDouble() * 0.35);
        Line l = rising(level, sky, spot.x, spot.y, spot.z, tall, 0.6 + RANDOM.nextDouble() * 0.8);
        if (l != null) l.heat = true;
    }

    private static double pixel(Line l) {
        if (l.column != null) return l.pixel;
        return Config.get().lines.size / 16 * (l.brief ? 0.8 : 0.8 + 0.6 * l.strong());
    }

    /** A stroke that passes close by is drawn finer, or it would fill the view. */
    private static double close(Line l, double head, Vec3 eye) {
        return Mth.clamp(0.45 + at(l.path, Math.clamp(head - 2, 0, l.end())).distanceTo(eye) / 24, 0.55, 1);
    }

    private static void spawn(ClientLevel level, Sky sky, Vec3 eye, float yaw, double range, double storm) {
        Wind.Now wind = sky.wind();
        if (wind.strength() <= 0) return;
        // mostly where the player looks, evenly over the ground
        double look = Math.toRadians(yaw + 90 + (RANDOM.nextInt(4) == 0 ? RANDOM.nextDouble() * 360 : (RANDOM.nextDouble() - 0.5) * 110));
        double far = 5 + (range - 5) * Math.sqrt(RANDOM.nextDouble());
        double x = eye.x + Math.cos(look) * far, z = eye.z + Math.sin(look) * far;
        double ground = sky.height(x, z);
        if (Double.isNaN(ground)) return;
        // over the void there is no ground to keep close to
        if (ground <= level.getMinY() + 1) ground = eye.y - 16;
        double low = ground + 1.5, high = Math.max(ground + 9, eye.y + 14);
        double y = Math.clamp(eye.y - 16 + RANDOM.nextDouble() * 30, low, high);
        if (RANDOM.nextInt(3) == 0) y = low + RANDOM.nextDouble() * Math.max(1, Math.min(20, high - low));
        double lift = sky.ridge(x, y, z);
        if (RANDOM.nextDouble() > (0.12 + 0.6 * Math.max(0, lift)) * (1 + 2 * storm)) return;
        // it starts upwind, so the middle of it passes the spot that was picked
        double back = 5 + RANDOM.nextDouble() * 4;
        x -= wind.x() * back;
        z -= wind.z() * back;
        List<Vec3> path = stream(level, sky, wind, x, Math.max(y - Math.max(0, lift) * 1.5, sky.height(x, z) + 1.2), z, 16 + (int) (Math.max(0, lift) * 4) + RANDOM.nextInt(8));
        if (path.size() < 14) return;
        Line l = new Line();
        l.path = path.toArray(Vec3[]::new);
        l.rise = lift;
        l.gale = storm;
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
        rising(level, sky, f.x(), f.y(), f.z(), tall, 1.3 + RANDOM.nextDouble() * 0.7);
    }

    private static @Nullable Line rising(ClientLevel level, Sky sky, double x, double base, double z, double tall, double radius) {
        // round the source by the golden angle, so they never crowd one side
        double angle = 2.4 * (columns++ % 1000), turn = 0.075 + RANDOM.nextDouble() * 0.03;
        Wind.Now wind = sky.wind();
        double lean = Math.min(0.12, wind.strength() * 0.012);
        List<Vec3> path = new ArrayList<>();
        double y = base + 0.5 + RANDOM.nextDouble() * 1.5;
        Vec3 last = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (y < base + tall) {
            double up = y - base, r = radius * (0.75 + 0.03 * up);
            Vec3 at = new Vec3(x + Math.cos(angle) * r + wind.x() * lean * up, y, z + Math.sin(angle) * r + wind.z() * lean * up);
            p.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            // steps of equal length along the turn
            if (last == null || at.distanceTo(last) >= STEP) path.add(last = at);
            y += 0.1;
            angle += turn * 0.4;
        }
        if (path.size() < 10) return null;
        Line l = new Line();
        l.path = path.toArray(Vec3[]::new);
        l.brief = true;
        l.rise = 4;
        l.speed = (3.6 + RANDOM.nextDouble()) / 20;
        add(level, l);
        return l;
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
        float dim = Math.min(1, 0.62f + 0.4f * Math.max(Math.max(0, open - level.getSkyDarken()), lamp) / 15f);
        // against a storm's dark sky they stand out like foam
        return Math.min(1, dim + 0.25f * level.getThunderLevel(1));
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
        double head = l.travel + partial * l.step, time = l.age + partial;
        double pixel = (l.column != null ? Mth.lerp(partial, l.pixelO, l.pixel) : pixel(l)) * close(l, head, cam), length = l.length(pixel), tail = head - length;
        double range = l.column != null ? far() : cfg.range;
        double from = Math.max(0, tail), to = Math.min(l.end(), head);
        if (to - from < pixel) return;
        double fade = Math.min(1, Math.min(time / FADE_IN, (l.end() + length - head) / l.speed / FADE_OUT));
        if (fade <= 0) return;
        int n = Math.max(1, (int) Math.ceil((to - from) / (l.brief ? Math.max(STEP / 3, pixel * 1.5) : STEP)));
        float shade = Mth.lerp(partial, l.shadeO, l.shade);
        // the drawing changes with the stroke's own travel, one step at a time like any vanilla sprite
        float v0 = Math.floorMod(l.frame + (int) (time / 5), FRAMES) * TALL / (float) (FRAMES * TALL), v1 = v0 + 1f / FRAMES;
        Vec3[] top = new Vec3[n + 1], bottom = new Vec3[n + 1];
        float[] a = new float[n + 1], u = new float[n + 1];
        // which side is up is settled once for the whole stroke, and kept while it stands nearly upright
        double mid = (from + to) / 2, lean = side(l, mid, cam).y;
        if (Math.abs(lean) > 0.25 || time <= 2) l.flipped = lean < 0;
        Vec3 before = null;
        for (int i = 0; i <= n; i++) {
            double s = from + (to - from) * i / n;
            Vec3 at = at(l.path, s).subtract(cam), across = side(l, s, cam);
            double dist = at.length();
            // where the path runs past the line of sight the strip must not turn over
            if (before == null ? l.flipped : across.dot(before) < 0) across = across.scale(-1);
            before = across;
            // a lazy ripple runs down the stroke and dies out at its front
            double k = Mth.clamp((s - tail) / length, 0, 1);
            at = at.add(across.scale(pixel * 1.3 * (1 - k) * Math.sin((s - tail) / pixel / 13 - time * 0.31)));
            across = across.scale(TALL * pixel / 2);
            top[i] = at.add(across);
            bottom[i] = at.subtract(across);
            u[i] = (float) k;
            // gone before it reaches the face, thin air at the far end, no hard cut where a path starts or stops
            double near = Mth.clamp((dist - 4) / 5, 0, 1), deep = Mth.clamp((range + 6 - dist) / 10, 0, 1);
            double ends = Math.min(1, Math.min(s / 1.5 + (tail > 0 ? 1 : 0), (l.end() - s) / 2.0 + (head < l.end() ? 1 : 0)));
            // seen from its end a stroke is a smudge: it thins out there
            double facing = Lift.smooth((slant(l, s, cam) - 0.08) / 0.22);
            a[i] = (float) (facing * cfg.alpha * (l.brief ? 1 : 0.6 + 0.4 * l.strong()) * Mth.lerp(partial, l.weightO, l.weight) * fade * near * deep * Math.max(0, ends));
        }
        for (int i = 0; i < n; i++) {
            corners(out, top[i], u[i], v0, a[i], top[i + 1], u[i + 1], v0, a[i + 1], bottom[i + 1], u[i + 1], v1, a[i + 1], shade);
            corners(out, top[i], u[i], v0, a[i], bottom[i + 1], u[i + 1], v1, a[i + 1], bottom[i], u[i], v1, a[i], shade);
        }
    }

    /** One triangle, always the same side out: the back of this type is shaded dark, and a twisted strip shows both. */
    private static void corners(Draw.Quads out, Vec3 a, float ua, float va, float aa, Vec3 b, float ub, float vb, float ab, Vec3 c, float uc, float vc, float ac, float shade) {
        boolean away = b.subtract(a).cross(c.subtract(a)).dot(a) > 0;
        corner(out, a, ua, va, aa, shade);
        if (away) corner(out, b, ub, vb, ab, shade);
        corner(out, c, uc, vc, ac, shade);
        if (!away) corner(out, b, ub, vb, ab, shade);
        corner(out, away ? c : b, away ? uc : ub, away ? vc : vb, away ? ac : ab, shade);
    }

    /** 0 where the stroke points straight at the eye, 1 where it is seen from the side. */
    private static double slant(Line l, double s, Vec3 cam) {
        Vec3 along = at(l.path, s + 0.3).subtract(at(l.path, s - 0.3)), way = at(l.path, s).subtract(cam);
        double size = along.length() * way.length();
        return size < 1e-6 ? 0 : along.cross(way).length() / size;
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
