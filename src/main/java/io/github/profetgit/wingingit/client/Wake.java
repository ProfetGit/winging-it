package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.client.Puffs.Sheet;
import io.github.profetgit.wingingit.flight.Glide;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a fast, low pass does to the world under it. Water: two lines of foam that open behind the flyer and spray that
 * curls away to both sides. Land: dust in the colour of the ground, powder on snow, torn blades on grass and leaves.
 */
public final class Wake {
    /** Slower or higher than this nothing stirs. */
    private static final double FAST = 13, HIGH = 2.6;
    /** Blocks between two clumps of a foam line. */
    private static final double STEP = 0.28;
    /** In your own eyes it starts this far down from the middle of the screen, 1 is the bottom edge: right under you is out of sight. */
    private static final double UNDER = 0.66;

    /** Ticks the foam lines stay away after a splash, so its ring is seen. */
    private static final int QUIET = 2;

    private record Touch(BlockPos pos, double top, double strong) {}

    /** Touches since the last tick: a player moves before the pictures do. */
    private static final Map<Player, Touch> TOUCHED = new WeakHashMap<>();
    private static final Map<Player, Integer> SPLASHED = new WeakHashMap<>();

    private Wake() {}

    /** Every glider in sight stirs what is under it, by how it moves. */
    /** Pictures in the air right now; for the tests. */
    public static int drawn() {
        return Puffs.alive();
    }

    static void tick(Player p, GlidePose pose) {
        Touch t = TOUCHED.remove(p);
        if (t != null) stir(p, t.pos, t.top, t.strong, true);
        if (!Glide.of(p).open() || pose.speed() < FAST || p.distanceToSqr(Minecraft.getInstance().gameRenderer.mainCamera().position()) > 64 * 64) return;
        Vec3 at = p.position().add(0, 0.2, 0);
        BlockHitResult hit = p.level().clip(new ClipContext(at, at.add(0, -HIGH - 0.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (hit.getType() == HitResult.Type.MISS) return;
        double low = Mth.clamp((HIGH - (at.y - 0.2 - hit.getLocation().y)) / (HIGH - 0.9), 0, 1), fast = Mth.clamp((pose.speed() - FAST) / 12, 0, 1);
        stir(p, hit.getBlockPos(), hit.getLocation().y, low * (0.4 + 0.6 * fast), false);
    }

    /** Touched in passing: a burst of it, a splash or a scuff. */
    static void skip(Player p, boolean water) {
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - (water ? 0.1 : 0.5), p.getZ());
        TOUCHED.put(p, new Touch(under, p.getY() + (water ? -0.06 : 0.02), 1));
        GliderSounds.skip(p, water);
        GlidePose.of(p).kick();
    }

    /** Feet down at a run: a little of it, less the slower. */
    static void landed(Player p) {
        double fast = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
        if (fast > 0.2) TOUCHED.put(p, new Touch(BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ()), p.getY() + 0.02, Math.min(1, fast)));
    }

    private static void stir(Player p, BlockPos pos, double top, double strong, boolean touch) {
        ClientLevel level = (ClientLevel) p.level();
        ParticleStatus much = Minecraft.getInstance().options.particles().get();
        Vec3 way = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo);
        double gone = way.length();
        if (gone < 1e-3 || much == ParticleStatus.MINIMAL) return;
        // a jump in place is no wake
        if (gone > 4) return;
        if (much == ParticleStatus.DECREASED) strong *= 0.5;
        Vec3 side = new Vec3(-way.z / gone, 0, way.x / gone);
        double ahead = own(p) ? Mth.clamp((p.getEyeY() - top) / Math.tan(Math.toRadians(Math.min(85, Mth.clamp(p.getXRot(), 0, 60) + under()))), 0.3, 3.6) : 0;
        if (level.getFluidState(pos).is(FluidTags.WATER)) water(level, p, pos, top, way, side, ahead, strong, touch);
        else if (!level.getFluidState(pos).isEmpty()) {
            for (int i = 0; touch && i < 5; i++) level.addParticle(ParticleTypes.LAVA, p.getX(), top + 0.1, p.getZ(), 0, 0, 0);
        } else land(level, p, pos, top, way, side, ahead, strong, touch);
    }

    /** Degrees under the middle of the view, by how wide it is right now: players set it, and speed widens it. */
    private static double under() {
        Minecraft mc = Minecraft.getInstance();
        double half = mc.options.fov().get() * mc.player.getFieldOfViewModifier(true, mc.options.fovEffectScale().get().floatValue()) / 2;
        return Math.toDegrees(Math.atan(UNDER * Math.tan(Math.toRadians(Math.min(half, 80)))));
    }

    private static boolean own(Player p) {
        Minecraft mc = Minecraft.getInstance();
        return p == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    /** {@code back} blocks behind where the flyer is now, {@code out} to its right. */
    private static Vec3 spot(Player p, double top, Vec3 way, Vec3 side, double back, double out) {
        double by = -back / way.length();
        return new Vec3(p.getX() + way.x * by + side.x * out, top, p.getZ() + way.z * by + side.z * out);
    }

    /** When in the tick the flyer was {@code back} blocks behind its end. */
    private static double when(double back, Vec3 way) {
        return Mth.clamp(1 - back / way.length(), 0, 1);
    }

    // ------------------------------------------------------------------ water

    private static void water(ClientLevel level, Player p, BlockPos pos, double top, Vec3 way, Vec3 side, double ahead, double strong, boolean touch) {
        int water = BiomeColors.getAverageWaterColor(level, pos), foam = tone(water, 0.94f), rim = tone(water, 0.5f), drop = Puffs.blend(0xFFFFFF, water, 0.1f);
        double gone = way.length();
        if (touch) {
            SPLASHED.put(p, p.tickCount);
            Puffs.add(level, Sheet.SPLASH, spot(p, top, way, side, 0.3 * gone - (ahead > 0 ? ahead + 0.8 : 0), 0), Vec3.ZERO, side, 15, foam, rim).late(0.7);
            for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) {
                Vec3 at = spot(p, top, way, side, 0.5 * i - ahead, s * (0.15 + 0.12 * i));
                throwUp(level, i < 2 ? Sheet.SPRAY_BIG : Sheet.SPRAY, at, way.scale(0.86 - 0.14 * i), side, s, 11 + i, drop, when(0.5 * i, way));
            }
        }
        boolean lines = p.tickCount - SPLASHED.getOrDefault(p, -100) > QUIET;
        // the two lines, clump by clump along the way since the last tick
        for (double back = Puffs.between(0, STEP); lines && back < gone; back += STEP) {
            for (int s = -1; s <= 1; s += 2) {
                if (!Puffs.chance(0.2 + 0.9 * strong)) continue;
                Vec3 at = spot(p, top, way, side, back - ahead + Puffs.between(-0.1, 0.1), s * ((ahead > 0 ? 0.55 : 0.4) + 0.1 * Puffs.between(-1, 1)));
                foam(level, at, side.scale(s * (0.03 + 0.045 * strong)), side, (int) (Puffs.between(15, 21) + 13 * strong), foam, rim, when(back, way));
            }
            if (strong > 0.5 && Puffs.chance(0.1 * strong))
                foam(level, spot(p, top, way, side, back - ahead, Puffs.between(-0.14, 0.14)), Vec3.ZERO, side, (int) Puffs.between(8, 13), foam, rim, when(back, way));
        }
        for (int s = -1; s <= 1; s += 2) {
            // off the outer edge of its line
            double back = Puffs.between(0, gone);
            if (strong > 0.3 && Puffs.chance(strong * 1.1))
                throwUp(level, Sheet.SPRAY, spot(p, top, way, side, back - ahead * Puffs.between(0.9, 1), s * (Puffs.between(0.42, 0.52) + (ahead > 0 ? 0.2 : 0))),
                    way.scale(ahead > 0 ? 0.92 : 0.82), side, s, (int) Puffs.between(8, 11), drop, when(back, way));
            if (strong > 0.7 && Puffs.chance((strong - 0.6) * 0.7))
                throwUp(level, Sheet.SPRAY_BIG, spot(p, top, way, side, back - ahead, s * (ahead > 0 ? 0.7 : 0.48)), way.scale(ahead > 0 ? 0.92 : 0.84), side, s, 11, drop, when(back, way));
        }
    }

    private static void foam(ClientLevel level, Vec3 at, Vec3 drift, Vec3 side, int life, int foam, int rim, double late) {
        if (level.getFluidState(BlockPos.containing(at.x, at.y - 0.1, at.z)).is(FluidTags.WATER)) Puffs.add(level, Sheet.FOAM, at, drift, side, life, foam, rim).drag(0.95).start(Puffs.between(0, 0.42)).late(late);
    }

    private static void throwUp(ClientLevel level, Sheet sheet, Vec3 at, Vec3 along, Vec3 side, int s, int life, int colour, double late) {
        Puffs.add(level, sheet, at, along.add(side.scale(s * 0.03)), lean(along, side, s), life, colour, colour).drag(0.94).late(late);
    }

    /** Out to its own side, and left behind: from the side it trails, from behind it opens. */
    private static Vec3 lean(Vec3 along, Vec3 side, int s) {
        return side.scale(s * 0.8).subtract(along.normalize().scale(0.6));
    }

    /** Between this water's own colour and foam. */
    private static int tone(int water, float foam) {
        int own = 0;
        for (int sh = 0; sh <= 16; sh += 8) own |= Math.min(255, Math.round((water >> sh & 255) * 0.72f + 8)) << sh;
        return Puffs.blend(own, 0xF2F8FC, foam);
    }

    // ------------------------------------------------------------------ land

    private static void land(ClientLevel level, Player p, BlockPos pos, double top, Vec3 way, Vec3 side, double ahead, double strong, boolean touch) {
        BlockState ground = level.getBlockState(pos), above = level.getBlockState(pos.above());
        if (ground.isAir()) return;
        // a thin layer of snow has no body: the pass finds the block under it
        boolean snow = above.is(Blocks.SNOW) || ground.is(BlockTags.SNOW), leaves = ground.is(BlockTags.LEAVES);
        boolean green = !snow && (leaves || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.MOSS_BLOCK));
        boolean loose = snow || ground.is(BlockTags.MINEABLE_WITH_SHOVEL);
        int map = ground.getMapColor(level, pos).col;
        int dust = 0xFF000000 | (snow ? 0xF4FAFF : Puffs.blend(map, loose ? 0xFFECCB : 0xF2F2F6, 0.3f));
        double much = green ? 0 : strong * (loose ? 1 : 0.6), gone = way.length();
        if (snow && above.is(Blocks.SNOW)) top = Math.max(top, pos.getY() + 1 + above.getShape(level, pos.above()).max(net.minecraft.core.Direction.Axis.Y));
        for (int s = -1; s <= 1; s += 2) {
            for (int i = strong > 0.6 ? 0 : 1; touch && !green && i < 3; i++)
                roll(level, i == 0 ? Sheet.DUST_BIG : Sheet.DUST, spot(p, top, way, side, 0.45 * i - ahead, s * (0.1 + 0.16 * i)), way.scale(0.8 - 0.2 * i), side, s, 15 + 2 * i, dust, when(0.45 * i, way));
            double back = Puffs.between(0, gone);
            // your own view passes it at once: more of it there
            for (int i = ahead > 0 ? 0 : 1; i < 2; i++) if (Puffs.chance(much))
                roll(level, Sheet.DUST, spot(p, top, way, side, back - ahead * Puffs.between(0.85, 1.1), s * (Puffs.between(0.1, 0.4) + (ahead > 0 ? 0.45 : 0))),
                    way.scale(ahead > 0 ? 0.92 : Puffs.between(0.66, 0.84)), side, s, (int) Puffs.between(12, 18), dust, when(back, way));
            if (loose && !green && strong > 0.7 && Puffs.chance((strong - 0.6) * 0.35))
                roll(level, Sheet.DUST_BIG, spot(p, top, way, side, back - ahead, s * (ahead > 0 ? 0.7 : 0.2)), way.scale(ahead > 0 ? 0.92 : 0.78), side, s, 17, dust, when(back, way));
        }
        if (green) {
            int tint = leaves ? leaf(level, pos, map) : ground.is(Blocks.GRASS_BLOCK) ? BiomeColors.getAverageGrassColor(level, pos.above()) : map;
            int blade = 0xFF000000 | Puffs.blend(tint, 0xEFFFC0, 0.14f);
            for (double n = (touch ? 12 : 4) * strong; n > 0; n--) {
                if (n < 1 && !Puffs.chance(n)) continue;
                int s = Puffs.chance(0.5) ? 1 : -1;
                double back = Puffs.between(0, gone);
                Vec3 at = spot(p, top + Puffs.between(0.05, 0.2), way, side, back - ahead * Puffs.between(0.8, 1.05), s * (Puffs.between(0.1, 0.6) + (ahead > 0 ? 0.35 : 0)));
                Vec3 speed = way.scale(ahead > 0 ? Puffs.between(0.82, 1) : Puffs.between(0.72, 0.95)).add(side.scale(s * Puffs.between(0.01, 0.07))).add(0, Puffs.between(0.09, 0.2), 0);
                Puffs.add(level, Sheet.BLADES, at, speed, side, (int) Puffs.between(12, 20), blade, blade).drag(0.94).fall(0.017).late(when(back, way));
            }
        }
        for (int i = 0; touch && i < 6; i++) {
            Vec3 at = spot(p, top + 0.1, way, side, Puffs.between(-0.3, 0.5) - ahead, Puffs.between(-0.4, 0.4));
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, way.x * 0.6, 0.15, way.z * 0.6);
        }
    }

    private static void roll(ClientLevel level, Sheet sheet, Vec3 at, Vec3 along, Vec3 side, int s, int life, int colour, double late) {
        Puffs.add(level, sheet, at, along.add(side.scale(s * 0.045)), lean(along, side, s), life, colour, colour).drag(0.9).late(late);
    }

    /** Most leaves take the colour of the place; cherry and the like have their own. */
    private static int leaf(ClientLevel level, BlockPos pos, int map) {
        return map == Blocks.OAK_LEAVES.defaultMapColor().col ? BiomeColors.getAverageFoliageColor(level, pos) : map;
    }

    static void submit(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) Puffs.submit(d, mc.gameRenderer.mainCamera().position(), mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
