package io.github.profetgit.wingingit.wind;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** The lit campfires around someone, looked up twice a second from the chunks' block entities. */
public final class Fires {
    /** A lit campfire: the middle of its top, and whether hay under it makes the column taller. */
    public record Fire(BlockPos pos, double x, double y, double z, boolean hay) {}

    private static final int EVERY = 10;
    private List<Fire> found = List.of();
    private long next = Long.MIN_VALUE;
    private int range;

    public List<Fire> near(Level level, double x, double z, int range) {
        long t = level.getGameTime();
        if (t < next && next <= t + EVERY && range <= this.range) return found;
        next = t + EVERY;
        this.range = range;
        List<Fire> out = new ArrayList<>();
        for (int cx = Mth.floor(x - range) >> 4; cx <= Mth.floor(x + range) >> 4; cx++)
            for (int cz = Mth.floor(z - range) >> 4; cz <= Mth.floor(z + range) >> 4; cz++) {
                //? if >=1.20.5 {
                if (!level.hasChunk(cx, cz) || !(level.getChunk(cx, cz) instanceof LevelChunk chunk)) continue;
                //?} else {
                /*if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                *///?}
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof CampfireBlockEntity)) continue;
                    BlockState s = be.getBlockState();
                    if (!CampfireBlock.isLitCampfire(s)) continue;
                    BlockPos p = be.getBlockPos();
                    out.add(new Fire(p, p.getX() + 0.5, p.getY() + 0.4375, p.getZ() + 0.5, s.getValue(CampfireBlock.SIGNAL_FIRE)));
                }
            }
        return found = out;
    }

    /** Open air from the fire up to a height. */
    static boolean clear(Level level, Fire f, double y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int up = f.pos.getY() + 1; up < y; up++) {
            p.set(f.pos.getX(), up, f.pos.getZ());
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }
}
