package io.github.profetgit.wingingit.wind;

import io.github.profetgit.wingingit.Config;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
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

    private record Node(float height, long until) {}

    /** Tests: this wind instead of the world's. */
    public static volatile Wind.@Nullable Now force;

    public final Level level;
    private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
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
    }

    public void set(long seed, Config.Rules rules) {
        this.seed = seed;
        this.rules = rules;
        at = Long.MIN_VALUE;
    }

    public Config.Rules rules() {
        return rules;
    }

    /** The Nether and the End have their own air later (M3): until then only the overworld blows. */
    public boolean blows() {
        return level.dimension() == Level.OVERWORLD;
    }

    public Wind.Now wind() {
        if (!blows()) return Wind.Now.CALM;
        if (force != null) return force;
        long t = level.getGameTime();
        if (t != at) {
            at = t;
            Wind.Now w = Wind.at(seed, t);
            now = new Wind.Now(w.x(), w.z(), w.strength() * rules.wind);
        }
        return now;
    }

    /** How hard a gust blows right now, 0 (none) to 1. */
    public double gust() {
        return 0;
    }

    /** Rising air at a point, from the terrain and the fires given. */
    public double lift(double x, double y, double z, List<Fires.Fire> fires) {
        return Lift.strongest(ridge(x, y, z), fire(x, y, z, fires));
    }

    public double ridge(double x, double y, double z) {
        if (!blows() || !open(x, y, z)) return 0;
        return Lift.ridge(rules.lift, this, wind(), x, y, z);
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
        return level.hasChunk(bx >> 4, bz >> 4) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) <= y + 2.5;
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
            if (!level.hasChunk(x >> 4, z >> 4)) return Float.NaN;
            sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        }
        reads += 4;
        // not all at once
        nodes.put(key, new Node(sum / 4, t + KEEP + (key * 31 & 31)));
        return sum / 4;
    }
}
