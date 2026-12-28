package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.net.GlideRequest;
import io.github.profetgit.wingingit.net.GlideRoll;
import io.github.profetgit.wingingit.wind.Sky;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Flying your own glider: opening on a fresh jump press, moving, landing, letting go. */
public final class LocalGlide {
    /** Speed of a wall hit that folds the glider, blocks per second. */
    private static final double THUD = 8;

    /** Ticks sneak is held before it lets go high up: a tap is a habit, not a wish to fall. */
    private static final int LET_GO = 5;
    /** Closer to the ground than this it lets go at once. */
    private static final double LOW = 4;
    /** Faster than this it skips off land and water it only brushes, instead of landing. */
    private static final double SKIP = 12.5;
    /** Skimming keeps the feet this far off the land ahead, and climbs over what stands up to {@code STEP} blocks above them. */
    private static final double CLEAR = 0.9, STEP = 3.5;
    /** Off the ground for less than this many ticks it still counts as a running start. */
    private static final int RUN_UP = 30;
    /** Blocks a tick that are left to run out after landing. */
    private static final double RUN_OUT = 0.5;

    /** Ticks sneak has been held; below zero while it is still held from before opening. */
    private static int sneaking;

    /** Forward was held from the run-up: it doesn't count as a dive until it was let go once. */
    private static boolean running;

    /** Ticks since the feet were last on the ground. */
    private static int off;

    /** The soaring left in you: it outlasts letting go and opening again, only the ground restores it. */
    private static double vigour = 1;

    private LocalGlide() {}

    /** A fresh jump press in the air. True when it opened the glider (the elytra then stays shut). */
    public static boolean tryOpen(LocalPlayer p) {
        Glide g = Glide.of(p);
        if (g.open()) {
            roll(p, g);
            return true;
        }
        if (!ClientSky.known() || g.wait > 0 || p.onGround() || Glide.barred(p)) return false;
        if (!Glide.room(p, ClientSky.of(p.level()), g, 2, p.getDeltaMovement())) return false;
        if (Glide.ready(p) == null) return Hint.torn(p);
        Vec3 v = p.getDeltaMovement().scale(20);
        running = p.zza > 0 || p.input.hasForwardImpulse();
        sneaking = p.input.keyPresses.shift() ? -1 : 0;
        g.set(true);
        g.flight = new GlidePhysics(v.x, v.y, v.z, p.getYRot());
        g.flight.vigour = vigour;
        if (off < RUN_UP) g.flight.running();
        ClientPlayNetworking.send(new GlideRequest(true));
        return true;
    }

    /** Jump in flight: a barrel roll, to the side you lean, else into the turn. */
    private static void roll(LocalPlayer p, Glide g) {
        GlidePhysics f = g.flight;
        if (f == null || under(p) < 2.5) return;
        int side = p.xxa != 0 ? (p.xxa < 0 ? 1 : -1) : f.turning < -15 ? -1 : 1;
        if (!f.roll(side)) return;
        GlidePose.of(p).roll(p, side);
        ClientPlayNetworking.send(new GlideRoll(p.getId(), side > 0));
    }

    public static void close(LocalPlayer p) {
        Glide g = Glide.of(p);
        if (!g.open()) return;
        g.set(false);
        p.resetFallDistance();
        ClientPlayNetworking.send(new GlideRequest(false));
    }

    static void tick(LocalPlayer p) {
        off = p.onGround() ? 0 : off + 1;
        if (p.onGround()) vigour = 1;
        Glide g = Glide.of(p);
        if (!g.open()) return;
        if (!p.input.keyPresses.shift()) sneaking = 0;
        else if (sneaking >= 0) sneaking++;
        if (Glide.barred(p) || sneaking > LET_GO || sneaking > 0 && !p.level().noCollision(p, p.getBoundingBox().expandTowards(0, -LOW, 0))) close(p);
    }

    /** In place of the game's own walking and falling; false when the glider is folded. */
    public static boolean travel(LocalPlayer p) {
        Glide g = Glide.of(p);
        GlidePhysics f = g.flight;
        if (!g.open() || f == null) return false;
        Sky sky = ClientSky.of(p.level());
        Config.Rules rules = sky.rules();
        double lift = sky.lift(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), Glide.FIRE_RANGE));
        if (p.zza <= 0) running = false;
        f.step(rules.flight, new GlidePhysics.Input(p.getXRot(), p.getYRot(), running ? 0 : Math.signum(p.zza), -Math.signum(p.xxa),
            p.hasEffect(MobEffects.SLOW_FALLING)), new GlidePhysics.Air(lift, under(p), clear(p, f, sky)));

        vigour = f.vigour;
        if (f.soared) {
            f.soared = false;
            GliderSounds.soar(p);
        }

        Vec3 want = new Vec3(f.vx, f.vy, f.vz).scale(GlidePhysics.DT);
        double water = water(p.level(), p.position().add(want));
        boolean wet = !Double.isNaN(water) && skips(p, f);
        if (wet) {
            want = new Vec3(want.x, water + 0.08 - p.getY(), want.z);
            f.skipped();
        }
        Vec3 from = p.position();
        p.setDeltaMovement(want);
        p.move(MoverType.SELF, want);
        Vec3 went = p.position().subtract(from);
        if (wet) Wake.skip(p, true);
        if (p.onGround()) {
            if (skips(p, f)) {
                f.skipped();
                p.setOnGround(false);
                p.setDeltaMovement(want.x, 0.05, want.z);
                Wake.skip(p, false);
                return true;
            }
            // touch down running: the last of the speed runs out over the ground
            double flat = want.horizontalDistance(), keep = Math.min(1, RUN_OUT / Math.max(flat, 1e-6));
            Wake.landed(p);
            close(p);
            p.setDeltaMovement(want.x * keep, 0, want.z * keep);
            return true;
        }
        if (p.horizontalCollision) {
            double kept = went.horizontalDistance() / Math.max(want.horizontalDistance(), 1e-6);
            if (f.speed > THUD && hop(p, f, want.subtract(went))) return true;
            if (kept < 0.5 && f.speed > THUD) {
                close(p);
                Glide.of(p).wait = 12;
                GliderSounds.bounce(p);
                p.setDeltaMovement(-want.x * 0.35, 0.12, -want.z * 0.35);
                return true;
            }
            f.scraped(went.horizontalDistance() > 0.05 ? Math.toDegrees(Math.atan2(-went.x, went.z)) : f.heading, kept);
        }
        return true;
    }

    /** Fast, not braking and not aimed at it: a touch in passing. */
    private static boolean skips(LocalPlayer p, GlidePhysics f) {
        return f.speed > SKIP && (p.zza >= 0 || running) && !p.input.keyPresses.shift() && p.getXRot() < 55
            && f.vy > -0.75 * Math.hypot(f.vx, f.vz);
    }

    /** The surface of the water or lava a place is just under; NaN when there is none, or it is deeper than that. */
    private static double water(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(at.x), Mth.floor(at.y - 0.05), Mth.floor(at.z));
        for (int i = 0; i < 3; i++) {
            FluidState here = level.getFluidState(pos);
            if (here.isEmpty()) return Double.NaN;
            double top = pos.getY() + here.getHeight(level, pos);
            pos.move(0, 1, 0);
            if (level.getFluidState(pos).isEmpty()) return at.y < top + 0.05 ? top : Double.NaN;
        }
        return Double.NaN;
    }

    /** How far below the feet land or water is, up to eight blocks. */
    static double under(LocalPlayer p) {
        Vec3 at = p.position().add(0, 0.2, 0);
        HitResult hit = p.level().clip(new ClipContext(at, at.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.MISS ? 100 : Math.max(0, at.y - 0.2 - hit.getLocation().y);
    }

    /** The least angle that clears the land the next second leads over. Walls and trees are the pilot's to steer round. */
    private static double clear(LocalPlayer p, GlidePhysics f, Sky sky) {
        double best = GlidePhysics.Air.FREE, flat = Math.hypot(f.vx, f.vz);
        if (flat < 8) return best;
        for (double t = 0.08; t < 0.9; t += 0.1) {
            int x = Mth.floor(p.getX() + f.vx * t), z = Mth.floor(p.getZ() + f.vz * t);
            if (!sky.loaded(x, z)) break;
            double up = p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - p.getY();
            if (up > STEP) break;
            double need = Math.atan2(up + CLEAR, flat * t);
            if (need < 0.95) best = Math.max(best, need);
        }
        return best;
    }

    /** Over a ledge of up to a block instead of into it. */
    private static boolean hop(LocalPlayer p, GlidePhysics f, Vec3 rest) {
        AABB box = p.getBoundingBox();
        for (double up : new double[] {0.55, 1.05}) {
            if (!p.level().noCollision(p, box.expandTowards(0, up, 0)) || !p.level().noCollision(p, box.move(rest.x, up, rest.z))) continue;
            p.setPos(p.getX() + rest.x, p.getY() + up, p.getZ() + rest.z);
            f.hopped(up);
            FlightView.hopped(up);
            return true;
        }
        return false;
    }
}
