package io.github.profetgit.wingingit.wind;

import io.github.profetgit.wingingit.WingingIt;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where hot blocks lie under a point. Squares of two by two columns are read downward from just over the point, only as
 * far as the first thing that would hide what is below it, and remembered for a few seconds.
 */
public final class Heat {
    public static final TagKey<Block> HOT = TagKey.create(Registries.BLOCK, WingingIt.id("hot"));
    /** Width of a square, and the height of the slice of the world one reading answers for. */
    public static final int SQUARE = 2, BAND = 8;
    private static final int KEEP = 60;

    /** A hot top at height {@code top}, with open air up to {@code ceiling}. */
    public record Surface(double top, double ceiling, boolean lake) {}

    private record Square(List<Surface> surfaces, long until) {}

    private record Lake(boolean is, long until) {}

    private final Level level;
    private final Long2ObjectOpenHashMap<Square> squares = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Lake> lakes = new Long2ObjectOpenHashMap<>();
    /** Columns read so far (tests). */
    public long reads;

    Heat(Level level) {
        this.level = level;
    }

    /** Rising air at a point: the strongest of the squares within reach. */
    double lift(Lift.Tuning t, double x, double y, double z) {
        if (t.hot <= 0) return 0;
        int band = Math.floorDiv(Mth.floor(y), BAND);
        double best = 0;
        for (int sx = Mth.floor((x - Lift.HOT_EDGE) / SQUARE); sx <= Mth.floor((x + Lift.HOT_EDGE) / SQUARE); sx++)
            for (int sz = Mth.floor((z - Lift.HOT_EDGE) / SQUARE); sz <= Mth.floor((z + Lift.HOT_EDGE) / SQUARE); sz++) {
                double off = Math.hypot(past(x, sx), past(z, sz));
                if (off >= Lift.HOT_EDGE) continue;
                for (Surface s : square(t, sx, band, sz))
                    if (y <= s.ceiling) best = Math.max(best, Lift.hot(t, s.lake, off, y - s.top));
            }
        return best;
    }

    private static double past(double v, int square) {
        return Math.max(0, Math.max(square * SQUARE - v, v - (square + 1) * SQUARE));
    }

    /** The hot tops a point in this square and band of height could be over. */
    public List<Surface> square(Lift.Tuning t, int sx, int band, int sz) {
        long key = BlockPos.asLong(sx, band, sz), now = level.getGameTime();
        Square c = squares.get(key);
        if (c != null && now < c.until && c.until <= now + KEEP + 40) return c.surfaces;
        LevelChunk chunk = level.getChunkSource().getChunkNow(sx * SQUARE >> 4, sz * SQUARE >> 4);
        if (chunk == null) return List.of();
        if (squares.size() > 8192) squares.clear();
        List<Surface> out = new ArrayList<>(1);
        for (int i = 0; i < SQUARE * SQUARE; i++) column(t, chunk, sx * SQUARE + i % SQUARE, band, sz * SQUARE + i / SQUARE, out);
        squares.put(key, new Square(out, now + KEEP + (key * 31 & 15)));
        return out;
    }

    private void column(Lift.Tuning t, LevelChunk chunk, int x, int band, int z, List<Surface> out) {
        reads++;
        int floor = band * BAND, ceiling = floor + BAND;
        int low = Math.max(level.getMinY(), floor - (int) Math.ceil(Math.max(t.hotHeight, t.lakeHeight)) - 1);
        // nothing that stops a player is over the height map's top (where there is a roof, the band starts under it)
        int y = Math.min(ceiling - 1, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (; y >= low; y--) {
            BlockState s = chunk.getBlockState(p.set(x, y, z));
            if (s.isAir()) continue;
            boolean lava = s.getFluidState().is(FluidTags.LAVA);
            if (lava || s.is(HOT)) {
                boolean full = lava || !s.getCollisionShape(level, p).isEmpty();
                add(out, new Surface(full ? y + 1 : y, ceiling, lava && lake(x, y, z)));
            } else if (s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty()) {
                continue;
            }
            if (y < floor) return;
            ceiling = y;
        }
    }

    private static void add(List<Surface> out, Surface s) {
        for (int i = 0; i < out.size(); i++) {
            Surface o = out.get(i);
            if (o.top != s.top) continue;
            out.set(i, new Surface(o.top, Math.max(o.ceiling, s.ceiling), o.lake || s.lake));
            return;
        }
        out.add(s);
    }

    /** Most of the nine by nine blocks around here are lava. */
    private boolean lake(int x, int y, int z) {
        int cx = (x >> 2) * 4 + 2, cz = (z >> 2) * 4 + 2;
        long key = BlockPos.asLong(x >> 2, y, z >> 2), now = level.getGameTime();
        Lake c = lakes.get(key);
        if (c != null && now < c.until && c.until <= now + KEEP + 40) return c.is;
        if (lakes.size() > 4096) lakes.clear();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int lava = 0;
        for (int dx = -4; dx <= 4; dx += 2)
            for (int dz = -4; dz <= 4; dz += 2) {
                LevelChunk chunk = level.getChunkSource().getChunkNow((cx + dx) >> 4, (cz + dz) >> 4);
                if (chunk != null && chunk.getFluidState(p.set(cx + dx, y, cz + dz)).is(FluidTags.LAVA)) lava++;
            }
        c = new Lake(lava >= 13, now + KEEP);
        lakes.put(key, c);
        return c.is;
    }
}
