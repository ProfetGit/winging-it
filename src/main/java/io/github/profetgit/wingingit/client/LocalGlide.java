package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.net.GlideRequest;
import io.github.profetgit.wingingit.wind.Sky;
import io.github.profetgit.wingingit.wind.Wind;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** Flying your own glider: opening on a fresh jump press, moving, landing, letting go. */
public final class LocalGlide {
    /** Speed of a wall hit that folds the glider, blocks per second. */
    private static final double THUD = 8;

    /** Ticks sneak is held before it lets go high up: a tap is a habit, not a wish to fall. */
    private static final int LET_GO = 5;
    /** Closer to the ground than this it lets go at once. */
    private static final double LOW = 4;

    /** Ticks sneak has been held; below zero while it is still held from before opening. */
    private static int sneaking;

    /** Forward was held from the run-up: it doesn't count as a dive until it was let go once. */
    private static boolean running;

    private LocalGlide() {}

    /** A fresh jump press in the air. True when it opened the glider (the elytra then stays shut). */
    public static boolean tryOpen(LocalPlayer p) {
        Glide g = Glide.of(p);
        if (g.open()) return true;
        if (!ClientSky.known() || g.wait > 0 || p.onGround() || Glide.barred(p)) return false;
        if (!Glide.room(p, ClientSky.of(p.level()), g, 2, p.getDeltaMovement())) return false;
        if (Glide.ready(p) == null) return Hint.torn(p);
        Vec3 v = p.getDeltaMovement().scale(20);
        running = p.zza > 0 || p.input.hasForwardImpulse();
        sneaking = p.input.keyPresses.shift() ? -1 : 0;
        g.set(true);
        g.flight = new GlidePhysics(v.x, v.y, v.z, p.getYRot());
        ClientPlayNetworking.send(new GlideRequest(true));
        return true;
    }

    public static void close(LocalPlayer p) {
        Glide g = Glide.of(p);
        if (!g.open()) return;
        g.set(false);
        p.resetFallDistance();
        ClientPlayNetworking.send(new GlideRequest(false));
    }

    static void tick(LocalPlayer p) {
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
        Wind.Now wind = sky.wind();
        double push = wind.strength() * rules.drift;
        if (p.zza <= 0) running = false;
        f.step(rules.flight, new GlidePhysics.Input(p.getXRot(), p.getYRot(), running ? 0 : Math.signum(p.zza), -Math.signum(p.xxa),
            p.hasEffect(MobEffects.SLOW_FALLING)), new GlidePhysics.Air(lift, wind.x() * push, wind.z() * push));

        Vec3 want = new Vec3(f.vx, f.vy, f.vz).scale(GlidePhysics.DT);
        Vec3 from = p.position();
        p.setDeltaMovement(want);
        p.move(MoverType.SELF, want);
        Vec3 went = p.position().subtract(from);
        if (p.onGround()) {
            // touch down running: the last of the speed runs out over the ground
            double flat = want.horizontalDistance(), keep = Math.min(1, 0.4 / Math.max(flat, 1e-6));
            close(p);
            p.setDeltaMovement(want.x * keep, 0, want.z * keep);
            return true;
        }
        if (p.horizontalCollision) {
            double kept = went.horizontalDistance() / Math.max(want.horizontalDistance(), 1e-6);
            if (kept < 0.5 && f.speed > THUD) {
                close(p);
                Glide.of(p).wait = 12;
                GliderSounds.bounce(p);
                p.setDeltaMovement(-want.x * 0.35, 0.12, -want.z * 0.35);
                return true;
            }
            f.slowed(Math.clamp(kept, 0.75, 1));
        }
        return true;
    }
}
