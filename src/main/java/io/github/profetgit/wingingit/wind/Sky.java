package io.github.profetgit.wingingit.wind;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * The air of one loaded world, on the client or the server: its wind now, and the lift at any point. The ground is read
 * from the height map vanilla gives both sides, so both work out the same air.
 */
public final class Sky implements Lift.Ground {
    /** The ground is averaged onto a grid this wide and read smoothly between its nodes: blocky steps make no jolts. */
    private static final int GRID = 4;
    private static final int KEEP = 100;
    private static final TagKey<Block> WARM = TagKey.create(Registries.BLOCK, WingingIt.id("warm_ground"));

    private record Node(float height, long until) {}

    private record Cell(long from, Thermals.@Nullable Column column, long until) {}

    /** Tests: this wind instead of the world's, and no warm air but {@link #forceColumn}. */
    public static volatile Wind.@Nullable Now force;
    /** Tests: a warm-air column that stands here. */
    public static volatile Thermals.@Nullable Column forceColumn;

    public final Level level;
    public final Heat heat;
    private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
    private long seed;
    private Config.Rules rules;
    private Wind.Now now = Wind.Now.CALM;
    private long at = Long.MIN_VALUE;
    /** Height-map reads so far (tests). */
    public long reads;

    public Sky(Level level, long seed, Config.Rules rules) {
        this.level = level;
        this.seed = seed;
        this.rules = rules;
        heat = new Heat(level);
    }

    public void set(long seed, Config.Rules rules) {
        this.seed = seed;
        this.rules = rules;
        at = Long.MIN_VALUE;
        cells.clear();
    }

    public Config.Rules rules() {
        return rules;
    }

    /** There is wind here: not in the Nether or under any other roof of the world. */
    public boolean blows() {
        return level.dimension() != Level.NETHER && !level.dimensionType().hasCeiling();
    }

    /** The wind as it pushes: weather and gusts included. */
    public Wind.Now wind() {
        Wind.Now w = base();
        double rain = rain(), thunder = level.canHaveWeather() ? level.getThunderLevel(1) : 0;
        if (rain == 0 && thunder == 0) return w;
        return new Wind.Now(w.x(), w.z(), w.strength() * Wind.weather(rain, thunder, gust()));
    }

    /** The wind without weather. */
    private Wind.Now base() {
        if (!blows()) return Wind.Now.CALM;
        if (force != null) return force;
        long t = level.getGameTime();
        if (t != at) {
            at = t;
            Wind.Now w = level.dimension() == Level.END ? Wind.end(seed) : Wind.at(seed, t);
            now = new Wind.Now(w.x(), w.z(), w.strength() * rules.wind);
        }
        return now;
    }

    /** The wind without its gusts: what lift and leaning columns go by, so a gust only ever pushes sideways. */
    public Wind.Now steady() {
        Wind.Now w = base();
        double rain = rain(), thunder = level.canHaveWeather() ? level.getThunderLevel(1) : 0;
        if (rain == 0 && thunder == 0) return w;
        return new Wind.Now(w.x(), w.z(), w.strength() * Wind.weather(rain, thunder, 0));
    }

    private double rain() {
        return level.canHaveWeather() ? level.getRainLevel(1) : 0;
    }

    /** How hard a gust blows right now, 0 (none) to 1. Only in a thunderstorm. */
    public double gust() {
        if (!blows() || !level.canHaveWeather()) return 0;
        double thunder = level.getThunderLevel(1);
        return thunder <= 0 ? 0 : thunder * Wind.gust(seed, level.getGameTime());
    }

    /** Rising air at a point, from the terrain, the heat and the fires given: the strongest of them. */
    public double lift(double x, double y, double z, List<Fires.Fire> fires) {
        double best = Lift.strongest(ridge(x, y, z), fire(x, y, z, fires));
        best = Lift.strongest(best, hot(x, y, z));
        return Lift.strongest(best, warm(x, y, z));
    }

    public double ridge(double x, double y, double z) {
        if (!blows() || !open(x, y, z)) return 0;
        return Lift.ridge(rules.lift, this, steady(), x, y, z);
    }

    public double hot(double x, double y, double z) {
        return heat.lift(rules.lift, x, y, z);
    }

    /** How much the ground gives off right now, 0..1: the overworld on a clear day. */
    public double warmth() {
        if (level.dimension() != Level.OVERWORLD) return 0;
        return Thermals.daylight(level.getOverworldClockTime(), rain());
    }

    public double warm(double x, double y, double z) {
        double warmth = warmth();
        if (warmth <= 0 || rules.lift.warm <= 0 || !open(x, y, z)) return 0;
        double best = 0;
        Wind.Now wind = steady();
        for (Thermals.Column c : columns(x, z, Thermals.REACH, 4))
            best = Math.max(best, Thermals.lift(rules.lift, c, wind, x, y, z) * warmth * c.life(level.getGameTime()));
        return best;
    }

    /**
     * The warm-air columns of the cells within {@code range} of a place, reading the ground of at most {@code fresh}
     * loaded cells that aren't known yet.
     */
    public List<Thermals.Column> columns(double x, double z, double range, int fresh) {
        List<Thermals.Column> out = new ArrayList<>();
        Thermals.Column forced = forceColumn;
        if (forced != null && level.dimension() == Level.OVERWORLD) out.add(forced);
        if (force != null || level.dimension() != Level.OVERWORLD) return out;
        long t = level.getGameTime();
        for (int cx = Math.floorDiv(Mth.floor(x - range), Thermals.CELL); cx <= Math.floorDiv(Mth.floor(x + range), Thermals.CELL); cx++)
            for (int cz = Math.floorDiv(Mth.floor(z - range), Thermals.CELL); cz <= Math.floorDiv(Mth.floor(z + range), Thermals.CELL); cz++) {
                Thermals.Spot spot = Thermals.spot(seed, cx, cz, t);
                long key = BlockPos.asLong(cx, 0, cz);
                Cell c = cells.get(key);
                if (c != null && c.from != spot.from()) c = null;
                if ((c == null || t >= c.until || c.until > t + KEEP + 40) && fresh > 0) {
                    Thermals.Read read = Thermals.read(spot, this::surface);
                    // land that isn't loaded must not use up the turn of the cells behind it: it is asked again soon
                    if (read.known()) fresh--;
                    if (cells.size() > 2048) cells.clear();
                    c = new Cell(spot.from(), read.column(), t + (read.known() ? KEEP + (key * 31 & 31) : 10));
                    cells.put(key, c);
                }
                if (c != null && c.column != null) out.add(c.column);
            }
        return out;
    }

    private Thermals.@Nullable Sample surface(int x, int z) {
        if (!loaded(x, z)) return null;
        reads++;
        int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos p = new BlockPos(x, height - 1, z);
        BlockState s = level.getBlockState(p);
        boolean warm = height > level.getMinY() && s.getFluidState().isEmpty()
            && (s.is(WARM) || level.getBiome(p).is(BiomeTags.IS_SAVANNA) || level.getBiome(p).is(BiomeTags.IS_BADLANDS));
        return new Thermals.Sample(height, warm);
    }

    /** The client's world claims to have every chunk; this asks whether it really does. */
    public boolean loaded(int x, int z) {
        return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
    }

    public double fire(double x, double y, double z, List<Fires.Fire> fires) {
        double best = 0;
        for (Fires.Fire f : fires) {
            double v = Lift.fire(rules.lift, f.hay(), f.x(), f.y(), f.z(), x, y, z);
            if (v > best && Fires.clear(level, f, y)) best = v;
        }
        return best;
    }

    /** Nothing overhead: a roof stops the wind's lift. */
    public boolean open(double x, double y, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        return loaded(bx, bz) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) <= y + 2.5;
    }

    @Override
    public double height(double x, double z) {
        double gx = x / GRID, gz = z / GRID;
        int x0 = Mth.floor(gx), z0 = Mth.floor(gz);
        double fx = gx - x0, fz = gz - z0;
        double a = node(x0, z0), b = node(x0 + 1, z0), c = node(x0, z0 + 1), d = node(x0 + 1, z0 + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    private float node(int gx, int gz) {
        long key = BlockPos.asLong(gx, 0, gz), t = level.getGameTime();
        Node n = nodes.get(key);
        if (n != null && t < n.until && n.until <= t + KEEP + 40) return n.height;
        if (nodes.size() > 8192) nodes.clear();
        float sum = 0;
        for (int i = 0; i < 4; i++) {
            int x = gx * GRID + (i & 1) * 2 - 1, z = gz * GRID + (i >> 1) * 2 - 1;
            if (!loaded(x, z)) return Float.NaN;
            sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        }
        reads += 4;
        // not all at once
        nodes.put(key, new Node(sum / 4, t + KEEP + (key * 31 & 31)));
        return sum / 4;
    }
}
