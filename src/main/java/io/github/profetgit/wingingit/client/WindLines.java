package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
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
 * The wind you can see while a glider is in your hand or over your head: a few long threads, a hair wide, that draw
 * themselves along the way the air takes and let go again from behind. Each keeps its distance from the others. Wind
 * that only passes by is the rarest and faintest; rising air is plainer, streams up a cliff the wind blows against and
 * winds up over a campfire, lava or warm ground. Some roll up at the end like a fern. A storm brings more and thicker ones.
 */
public final class WindLines {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Blocks between the points of a path. */
    private static final double STEP = 0.5;
    /** The drawn thread (wind_line.png): two rows in the middle, one towards both ends. */
    public static final Identifier ART = WingingIt.id("textures/misc/wind_line.png");
    public static final int WIDE = 96, TALL = 3;
    /** How solid passing wind and strongly rising air are, before the player's own setting. */
    private static final double FAINT = 0.45, SOLID = 1;
    /** Blocks between the middles of two threads of a kind. */
    private static final double GAP = 9;
    /** How thin a thread may look far off and how thick close by, as a share of its distance; and up warm air, which must show from afar. */
    private static final double HAIR = 0.0026, NEAR = 0.0034, FAR_HAIR = 0.0032;
    /** Blocks up and round for each block of a thread up warm air: steep, or its turns look like corners from the side. */
    private static final double CLIMB = 0.8, TURN = 0.6;
    /** Hot places remembered, and places looked at each tick. */
    private static final int SPOTS = 32, LOOKS = 4;

    /** What the air rises from, or only passes over. */
    private enum From { WIND, LAND, FIRE, HOT, COLUMN, RUSH }

    private static final class Line {
        From from;
        Vec3[] path;
        /** Points before the roll it may end in. */
        int body;
        /** Ticks lived and to live. */
        int age, life;
        /** How fast the air rises along it, and how stormy it was when it came up. */
        double rise, gale;
        Thermals.@Nullable Column column;
        float weight = 1, weightO = 1, shade = 1, shadeO = 1;
        boolean flipped;

        double end() {
            return (path.length - 1) * STEP;
        }

        Vec3 middle() {
            return path[body / 2];
        }
    }

    private static final List<Line> LINES = new ArrayList<>();
    private static final Fires FIRES = new Fires();
    private static int columns, pause;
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
        return count(From.COLUMN);
    }

    public static int heat() {
        return count(From.HOT);
    }

    /** Most at once, out of the player's own number: passing by, rising along land, over one fire, over hot blocks, up one column. */
    private static int most(From from) {
        int all = Config.get().lines.count, passing = Math.max(1, all / 4);
        return switch (from) {
            case WIND -> passing;
            case LAND -> Math.max(1, all - passing);
            case FIRE -> all >= 9 ? 2 : 1;
            case HOT, COLUMN, RUSH -> Math.max(2, all / 3);
        };
    }

    private static int count(From from) {
        int n = 0;
        for (Line l : LINES) if (l.from == from) n++;
        return n;
    }

    /** Tests: the mean climb of the lines near a point, as a share of their length. */
    public static double slope(Vec3 at, double range) {
        double sum = 0;
        int n = 0;
        for (Line l : LINES) {
            Vec3 a = l.path[0], b = l.path[l.body - 1];
            if (a.distanceTo(at) > range) continue;
            sum += (b.y - a.y) / ((l.body - 1) * STEP);
            n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        LINES.removeIf(l -> ++l.age >= l.life);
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
            if ((l.age + l.life) % 10 == 0) l.shade = shade(level, at(l.path, l.end() * Math.clamp(l.age / (double) l.life, 0, 1)));
        }
        fires(level, sky, eye, cfg);
        warmAir(level, sky, eye);
        hotAir(level, sky, eye, cfg);
        rush(level, p, eye);
        double storm = level.canHaveWeather() ? Math.min(1, (level.getRainLevel(1) + level.getThunderLevel(1)) / 2) : 0;
        if (--pause > 0) return;
        for (int i = 0; i < 5; i++) if (spawn(level, sky, eye, mc.gameRenderer.mainCamera().yRot(), cfg.range, storm)) {
            pause = 5;
            break;
        }
    }

    private static boolean crowded(From from, Vec3 middle) {
        for (Line l : LINES) if (l.from == from && l.middle().distanceToSqr(middle) < GAP * GAP) return true;
        return false;
    }

    // ------------------------------------------------------------------ where they come from

    private static void fires(ClientLevel level, Sky sky, Vec3 eye, Config.Lines cfg) {
        for (Fires.Fire f : FIRES.near(level, eye.x, eye.z, (int) Math.min(cfg.range, 48))) {
            Vec3 fire = new Vec3(f.x(), f.y(), f.z());
            if (eye.distanceTo(fire) >= cfg.range || RANDOM.nextInt(12) != 0) continue;
            int here = 0;
            for (Line l : LINES) if (l.from == From.FIRE && l.path[0].distanceToSqr(fire) < 25) here++;
            if (here >= most(From.FIRE)) continue;
            double tall = (f.hay() ? sky.rules().lift.hayHeight : sky.rules().lift.fireHeight) * (0.75 + RANDOM.nextDouble() * 0.25);
            rising(level, sky, From.FIRE, f.x(), f.y(), f.z(), tall, 1.1 + RANDOM.nextDouble() * 0.6);
        }
    }

    /** How far off a column of warm air is shown. */
    private static double far() {
        return Math.min(192, Config.get().lines.range * 3);
    }

    /** A few slow ones turning up each column of warm air in sight, the nearest first. */
    private static void warmAir(ClientLevel level, Sky sky, Vec3 eye) {
        double warmth = sky.warmth(), far = far();
        long t = level.getGameTime();
        List<Thermals.Column> near = warmth > 0 ? sky.columns(eye.x, eye.z, far, 1) : new ArrayList<>();
        near.sort(Comparator.comparingDouble(c -> Math.hypot(c.x() - eye.x, c.z() - eye.z)));
        for (Line l : LINES) {
            if (l.column == null) continue;
            l.weightO = l.weight;
            l.weight = (float) (warmth * l.column.life(t));
        }
        LINES.removeIf(l -> l.column != null && l.weight <= 0 && l.weightO <= 0);
        for (Thermals.Column c : near) {
            float weight = (float) (warmth * c.life(t));
            if (weight <= 0 || warm() >= most(From.COLUMN) * 3 + 2 || Math.hypot(c.x() - eye.x, c.z() - eye.z) > far) continue;
            int here = 0;
            for (Line l : LINES) if (l.column != null && l.column.x() == c.x() && l.column.z() == c.z()) here++;
            boolean inside = off(sky, c, eye) < c.radius() * 1.5;
            // one more round the one you are in, where some are behind you
            if (here < most(From.COLUMN) + (inside ? 1 : 0) && RANDOM.nextInt(here < 2 ? 4 : 10) == 0) turning(level, sky, eye, c, weight, here < 2);
        }
    }

    /** How far the eye is from the middle of a column, which leans downwind higher up. */
    private static double off(Sky sky, Thermals.Column c, Vec3 eye) {
        Wind.Now wind = sky.steady();
        double lean = c.lean(wind, eye.y);
        return Math.hypot(c.x() + wind.x() * lean - eye.x, c.z() + wind.z() * lean - eye.z);
    }

    /** One winding up a stretch of a column, leaning downwind with it. */
    private static void turning(ClientLevel level, Sky sky, Vec3 eye, Thermals.Column c, float weight, boolean underway) {
        double top = c.top(sky.rules().lift), span = 20 + RANDOM.nextDouble() * 8;
        int k = columns++ % 1000;
        double low = c.ground() + 1, high = Math.max(low + 1, top - span - 1);
        // in or near a column most of them pass where the eye is
        if (k % 4 != 0 && off(sky, c, eye) < 40) {
            low = Math.clamp(eye.y - 24, low, high - 1);
            high = Math.clamp(eye.y + 10, low + 1, high);
        }
        boolean inside = off(sky, c, eye) < c.radius() * 1.5;
        // round the one you are in they climb about as fast as you do: level with the eye, wide enough to stay in view
        if (inside) {
            low = Math.clamp(eye.y - 12, c.ground() + 1, Math.max(c.ground() + 2, top - 8));
            high = low + 12;
        }
        double radius = c.radius() * (inside ? 1.05 : 0.6) + c.radius() * 0.25 * RANDOM.nextDouble(), half = span / 2 * TURN / CLIMB / radius;
        // of a few places the one with the most room round it, so they stand evenly round the column and up it
        double y = low, angle = 0, room = -1;
        for (int i = 0; i < 6; i++) {
            double ty = low + RANDOM.nextDouble() * (high - low), ta = RANDOM.nextDouble() * Math.PI * 2, tr = 1e9;
            Vec3 middle = new Vec3(c.x() + Math.cos(ta + half) * radius, ty + span / 2, c.z() + Math.sin(ta + half) * radius);
            for (Line l : LINES) if (l.column != null && l.column.x() == c.x() && l.column.z() == c.z()) tr = Math.min(tr, l.middle().distanceToSqr(middle));
            if (tr <= room) continue;
            room = tr;
            y = ty;
            angle = ta;
        }
        double end = Math.min(top, y + span);
        Wind.Now wind = sky.steady();
        List<Vec3> path = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (; y < end; y += STEP * CLIMB) {
            double lean = c.lean(wind, y);
            Vec3 at = new Vec3(c.x() + Math.cos(angle) * radius + wind.x() * lean, y, c.z() + Math.sin(angle) * radius + wind.z() * lean);
            p.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) break;
            path.add(at);
            angle += STEP * TURN / radius;
        }
        if (path.size() < 16) return;
        Line l = line(From.COLUMN, path, 3, 8.5);
        l.column = c;
        l.weight = l.weightO = weight;
        // the first ones of a column are under way already, so it isn't bare
        if (underway) l.age = (int) (l.life * (0.15 + 0.4 * RANDOM.nextDouble()));
        add(level, l);
    }

    /** Short rising ones over lava, magma and fire, like the ones over a campfire. */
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
        if (HOT.isEmpty() || heat() >= most(From.HOT) || RANDOM.nextInt(6) != 0) return;
        Vec3 spot = HOT.get(RANDOM.nextInt(HOT.size()));
        for (Line l : LINES) if (l.from == From.HOT && l.path[0].distanceToSqr(spot) < 30) return;
        Heat.Surface surface = null;
        for (Heat.Surface s : sky.heat.square(t, Mth.floor(spot.x / Heat.SQUARE), Math.floorDiv(Mth.floor(spot.y), Heat.BAND), Mth.floor(spot.z / Heat.SQUARE)))
            if (s.top() == spot.y) surface = s;
        if (surface == null) {
            HOT.remove(spot);
            return;
        }
        double tall = (surface.lake() ? t.lakeHeight * 0.6 : t.hotHeight) * (0.65 + RANDOM.nextDouble() * 0.35);
        rising(level, sky, From.HOT, spot.x, spot.y, spot.z, tall, 0.8 + RANDOM.nextDouble());
    }

    /** Still air you tear past: a few short ones that hang along your way, well off to the side, only when really fast. */
    private static void rush(ClientLevel level, LocalPlayer p, Vec3 eye) {
        GlidePhysics f = Glide.of(p).flight;
        if (f == null || f.speed < 19 || count(From.RUSH) >= most(From.RUSH) || RANDOM.nextInt(4) != 0) return;
        Vec3 way = new Vec3(f.vx, f.vy, f.vz).normalize(), side = new Vec3(-way.z, 0, way.x).normalize(), over = side.cross(way);
        double angle = RANDOM.nextDouble() * Math.PI * 2, off = 3.5 + RANDOM.nextDouble() * 4;
        Vec3 at = eye.add(way.scale(f.speed * (0.7 + RANDOM.nextDouble() * 0.5))).add(side.scale(Math.cos(angle) * off)).add(over.scale(Math.sin(angle) * off));
        List<Vec3> path = new ArrayList<>();
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        double wave = RANDOM.nextDouble() * 6.28;
        for (int i = 0; i < 16; i++) {
            Vec3 spot = at.subtract(way.scale(i * STEP)).add(over.scale(0.12 * Math.sin(i * 0.25 + wave)));
            b.set(Mth.floor(spot.x), Mth.floor(spot.y), Mth.floor(spot.z));
            if (!level.getBlockState(b).isAir()) return;
            path.add(spot);
        }
        Line l = new Line();
        l.from = From.RUSH;
        l.body = path.size();
        l.rise = 1.4;
        l.path = path.toArray(Vec3[]::new);
        l.life = 16;
        add(level, l);
    }

    private static boolean spawn(ClientLevel level, Sky sky, Vec3 eye, float yaw, double range, double storm) {
        Wind.Now wind = sky.wind();
        if (wind.strength() <= 0) return false;
        // mostly where the player looks, evenly over the ground
        double way = Math.toRadians(yaw + 90 + (RANDOM.nextInt(4) == 0 ? RANDOM.nextDouble() * 360 : (RANDOM.nextDouble() - 0.5) * 100));
        double far = 8 + (range - 8) * Math.sqrt(RANDOM.nextDouble());
        double x = eye.x + Math.cos(way) * far, z = eye.z + Math.sin(way) * far;
        double ground = sky.height(x, z);
        if (Double.isNaN(ground)) return false;
        // over the void there is no ground to keep close to
        if (ground <= level.getMinY() + 1) ground = eye.y - 16;
        double low = ground + 1.5, high = Math.max(ground + 9, eye.y + 12);
        double y = Math.clamp(eye.y - 16 + RANDOM.nextDouble() * 28, low, high);
        if (RANDOM.nextInt(3) == 0) y = low + RANDOM.nextDouble() * Math.max(1, Math.min(20, high - low));
        double lift = sky.ridge(x, y, z);
        boolean rises = lift > 0.9;
        From from = rises ? From.LAND : From.WIND;
        if (count(from) >= most(from) * (1 + storm)) return false;
        // it starts upwind, so the middle of it passes the spot that was picked
        double back = 5 + RANDOM.nextDouble() * 4;
        x -= wind.x() * back;
        z -= wind.z() * back;
        y = Math.max(y - Math.max(0, lift) * 1.5, sky.height(x, z) + 1.2);
        int points = 24 + (int) (Math.max(0, lift) * 5) + RANDOM.nextInt(10);
        List<Vec3> path = stream(level, sky, wind, x, y, z, points);
        if (path.size() < 18 || crowded(from, path.get(path.size() / 2))) return false;
        double speed = (4 + wind.strength() * 0.7 + Math.max(0, lift) * 0.6) * (0.9 + RANDOM.nextDouble() * 0.2);
        Line l = line(from, path, lift, speed);
        l.gale = storm;
        add(level, l);
        return true;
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
            climb += Mth.clamp(want - climb, -0.08, 0.16);
            double flat = Math.cos(climb) * STEP, sway = 0.06 * Math.sin(i * 0.15 + wave * 2);
            x += wind.x() * flat - wind.z() * sway;
            z += wind.z() * flat + wind.x() * sway;
            y += Math.sin(climb) * STEP + 0.045 * Math.sin(i * 0.17 + wave);
        }
        return out;
    }

    /** Rolls the end of a path up like a fern, square to the eye. */
    private static void curl(List<Vec3> path, double wide, double turns) {
        Vec3 at = path.get(path.size() - 1), way = at.subtract(path.get(path.size() - 3)).normalize();
        // flat to the eye, for from its edge a roll is only a bent line; none on a thread that runs straight away from it
        Vec3 up = way.cross(at.subtract(Minecraft.getInstance().gameRenderer.mainCamera().position()).normalize());
        if (up.lengthSqr() < 0.35) return;
        up = up.normalize();
        // a level one rolls up and back over itself, a steep one back into the wind
        if (Math.abs(up.y) > 0.3 ? up.y < 0 : up.dot(new Vec3(way.x, 0, way.z)) > 0) up = up.scale(-1);
        double angle = 0, all = turns * Math.PI * 2;
        while (angle < all) {
            double r = Mth.lerp(angle / all, wide, wide * 0.5);
            angle += STEP / r;
            at = at.add(way.scale(Math.cos(angle) * STEP)).add(up.scale(Math.sin(angle) * STEP));
            path.add(at);
        }
    }

    private static void rising(ClientLevel level, Sky sky, From from, double x, double base, double z, double tall, double radius) {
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
        if (path.size() < 10) return;
        add(level, line(from, path, 4, 4.5 + RANDOM.nextDouble()));
    }

    /** {@code speed} in blocks a second. */
    private static Line line(From from, List<Vec3> path, double rise, double speed) {
        Line l = new Line();
        l.from = from;
        l.body = path.size();
        l.rise = rise;
        if (from != From.COLUMN && RANDOM.nextInt(from == From.WIND ? 4 : 2) == 0) curl(path, 1.3, 1.2);
        l.path = path.toArray(Vec3[]::new);
        l.life = Math.max(12, (int) (l.end() / speed * 24));
        return l;
    }

    private static void add(ClientLevel level, Line l) {
        l.shade = l.shadeO = shade(level, l.path[0]);
        LINES.add(l);
    }

    /** White by day, a little dimmer at night, and never dark: no shadow, unlit block or shader pack turns a line grey. */
    static float shade(ClientLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        int light = Light.at(level, p), lamp = LightCoordsUtil.block(light);
        // fresh land may not have its light yet: under the open sky it is as bright as the sky
        int open = at.y >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) ? 15 : LightCoordsUtil.sky(light);
        float dim = Math.min(1, 0.62f + 0.4f * Math.max(Math.max(0, open - level.getSkyDarken()), lamp) / 15f);
        // against a storm's dark sky they stand out like foam
        return Math.min(1, dim + 0.25f * level.getThunderLevel(1));
    }

    // ------------------------------------------------------------------ drawing

    static void submit(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        if (LINES.isEmpty() || mc.level == null) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        d.glow(ART, out -> {
            for (Line l : LINES) draw(out, l, cam, partial);
        });
    }

    /** The same for threads that aren't the wind's. */
    static double thin(double dist) {
        return Config.get().lines.size * Math.max(Math.min(1 / 16.0, dist * NEAR), dist * HAIR);
    }

    /** One piece of a strip: from the pair a (upper) and b to the pair c and e. */
    static void piece(Draw.Quads out, Vec3 a, Vec3 b, float u0, float alpha0, Vec3 c, Vec3 e, float u1, float alpha1) {
        corners(out, a, u0, 0, alpha0, c, u1, 0, alpha1, e, u1, 1, alpha1, 1);
        corners(out, a, u0, 0, alpha0, e, u1, 1, alpha1, b, u0, 1, alpha0, 1);
    }

    /** The size of a drawn pixel: a block's own at most until that is thinner than a hair, thicker in a gale. */
    private static double pixel(Line l, double dist) {
        double hair = dist * (l.column != null ? FAR_HAIR : HAIR);
        return Config.get().lines.size * Math.max(Math.min(1 / 16.0, dist * NEAR), hair) * (1 + 0.6 * l.gale);
    }

    /** Rising air is more solid than wind that only passes by. */
    private static double alpha(Line l, float partial) {
        double strong = Math.clamp(Math.max((l.rise - 0.4) / 2, l.gale * 0.7), 0, 1);
        return Config.get().lines.alpha * Mth.lerp(strong, FAINT, SOLID) * Mth.lerp(partial, l.weightO, l.weight);
    }

    /** Gone before it reaches the face, thin air at the far end. */
    private static double depth(Line l, double dist) {
        double range = l.column != null ? far() : Config.get().lines.range;
        if (l.from == From.RUSH) return Mth.clamp((dist - 2) / 3, 0, 1);
        return Mth.clamp((dist - 5) / 7, 0, 1) * Mth.clamp((range + 8 - dist) / 14, 0, 1);
    }

    /**
     * A strip along the path between where it has got to and where it has gone again. It turns only about its own length
     * to face the eye, so it stays put in the world when the head turns; the drawn top edge is always the upper one.
     */
    private static void draw(Draw.Quads out, Line l, Vec3 cam, float partial) {
        double k = Math.clamp((l.age + partial) / l.life, 0, 1), end = l.end();
        double pixel = pixel(l, at(l.path, end * k).distanceTo(cam));
        // the front runs out ahead and slows, the end lets go later, faster and faster, and whips through a roll. It comes
        // and goes by its length: a see-through thread before a cloud shows the sky through it, so fading there would pop
        double a0 = Math.min(1, k / 0.85), b0 = Math.clamp((k - 0.2) / 0.8, 0, 1);
        double head = end * (1 - Math.pow(1 - a0, 1.5)), tail = end * Math.pow(b0, 1.7);
        double fade = Math.min(1, Math.min(k * 10, (1 - k) * 14));
        if (head - tail < pixel * 2) return;
        // a roll and the turn round a column need finer pieces than a thread along the land
        int n = Math.max(2, (int) Math.ceil((head - tail) / STEP * (l.path.length > l.body ? 3 : l.from == From.LAND || l.from == From.WIND ? 1 : 2)));
        float shade = Mth.lerp(partial, l.shadeO, l.shade);
        // pointing at the eye it would be a scribble, so then all of it is left out
        double turned = (slant(l, tail + (head - tail) * 0.2, cam) + slant(l, (head + tail) / 2, cam) + slant(l, tail + (head - tail) * 0.8, cam)) / 3;
        double solid = alpha(l, partial) * fade * Lift.smooth((turned - 0.15) / 0.25), wide = WIDE * pixel, mid = (head + tail) / 2;
        Vec3[] top = new Vec3[n + 1], bottom = new Vec3[n + 1];
        float[] a = new float[n + 1], u = new float[n + 1];
        // which side is up is settled once for the whole stroke, and kept while it stands nearly upright
        double lean = side(l, mid, cam).y;
        if (Math.abs(lean) > 0.25 || l.age <= 2) l.flipped = lean < 0;
        Vec3 before = null;
        for (int i = 0; i <= n; i++) {
            double s = tail + (head - tail) * i / n;
            Vec3 at = at(l.path, s).subtract(cam), across = side(l, s, cam);
            // where the path runs past the line of sight the strip must not turn over
            if (before == null ? l.flipped : across.dot(before) < 0) across = across.scale(-1);
            before = across;
            double dist = at.length();
            across = across.scale(TALL * pixel(l, dist) / 2);
            top[i] = at.add(across);
            bottom[i] = at.subtract(across);
            // both drawn ends stay whole at any length: only the even middle grows
            u[i] = (float) (head - tail <= wide ? (s - tail) / (head - tail) : s >= mid ? Math.max(0.5, 1 - (head - s) / wide) : Math.min(0.5, (s - tail) / wide));
            // thin air at both ends
            double ends = Math.min(1, Math.min(s - tail, head - s) / Math.min(1.5, (head - tail) * 0.2));
            a[i] = (float) (solid * ends * depth(l, dist));
        }
        for (int i = 0; i < n; i++) {
            corners(out, top[i], u[i], 0, a[i], top[i + 1], u[i + 1], 0, a[i + 1], bottom[i + 1], u[i + 1], 1, a[i + 1], shade);
            corners(out, top[i], u[i], 0, a[i], bottom[i + 1], u[i + 1], 1, a[i + 1], bottom[i], u[i], 1, a[i], shade);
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

    /** A solid little square, for drops. */
    static void square(Draw.Quads out, Vec3 at, Vec3 across, Vec3 up, float alpha, float shade) {
        Vec3 a = at.add(across).add(up), b = at.subtract(across).add(up), c = at.subtract(across).subtract(up), d = at.add(across).subtract(up);
        corners(out, a, 0.5f, 0.5f, alpha, b, 0.5f, 0.5f, alpha, c, 0.5f, 0.5f, alpha, shade);
        corners(out, a, 0.5f, 0.5f, alpha, c, 0.5f, 0.5f, alpha, d, 0.5f, 0.5f, alpha, shade);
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
        return curve(path, s / STEP);
    }

    /** The same, {@code k} counted in points. */
    static Vec3 curve(Vec3[] path, double k) {
        k = Math.clamp(k, 0, path.length - 1.0001);
        int i = (int) k;
        double t = k - i;
        Vec3 a = path[Math.max(0, i - 1)], b = path[i], c = path[i + 1], d = path[Math.min(path.length - 1, i + 2)];
        return new Vec3(curve(a.x, b.x, c.x, d.x, t), curve(a.y, b.y, c.y, d.y, t), curve(a.z, b.z, c.z, d.z, t));
    }

    private static double curve(double a, double b, double c, double d, double t) {
        return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }
}
