package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.item.GliderItem;
import io.github.profetgit.wingingit.wind.Sky;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * How a player hangs under the glider and what the cloth does, for you and for the others: worked out every tick from
 * the way they move and the air they are in, never sent. The body is a pendulum under the bar, the cloth fills, ripples
 * and snaps.
 */
public final class GlidePose {
    public interface Holder {
        GlidePose wingingit$pose();
    }

    /**
     * What the renderer gets. Angles in degrees: {@code bank} right side down, {@code nose} up, {@code trail} the body's
     * feet behind the wing (below zero: swung out in front), {@code lean} the body right of the wing. {@code fill} is
     * the cloth's load (0 slack, 1 flying, above in lift), {@code snap} the shiver after it opens, {@code ripple} 0..1,
     * {@code wave} the phase of everything that flutters, {@code left}, {@code right} and {@code roof} how far that part
     * folds out of the way, {@code flare} the feet reaching for the ground, {@code legs} how far they lag behind the body,
     * {@code torn} holes in the cloth.
     */
    public record Shown(float open, float bank, float nose, float trail, float lean, float fill, float snap, float ripple, float wave,
                        float left, float right, float roof, float flare, float fast, float legs, float course, int color, boolean torn) {
        /** First the arms lift the rolled bundle: 0..1, eased. */
        public float arms() {
            return smooth(open / 0.42f);
        }

        /** On the way up the bundle turns across both hands. */
        public float across() {
            return smooth((open - 0.08f) / 0.28f);
        }

        /** Then it unrolls: 0 while it is still a bundle in the hand. */
        public float cloth() {
            return Mth.clamp((open - 0.36f) / 0.64f, 0, 1);
        }

        /** The unrolling, eased: the body hangs as the cloth catches. */
        public float up() {
            return smooth(cloth());
        }

        /** A steady pose with no air of its own, for the settings screen's previews. */
        public static Shown still(float open, float bank, float nose, float course, float seconds) {
            return new Shown(open, bank, nose, 12, 0, 0.75f, 0, 0.1f, seconds * 9, 0, 0, 0, 0, 0, 0, course, GliderItem.CREAM, false);
        }

        private static float smooth(float t) {
            t = Mth.clamp(t, 0, 1);
            return t * t * (3 - 2 * t);
        }
    }

    public static final RenderStateDataKey<Shown> KEY = RenderStateDataKey.create(() -> "wingingit glide");
    /** Ticks to open and to roll it up again. */
    private static final float STEP = 1 / 6f, FOLD = 1 / 7f;

    private final Spring bank = new Spring(8, 0.75f), nose = new Spring(7, 0.8f), trail = new Spring(6.2f, 0.34f), lean = new Spring(7, 0.42f),
        fill = new Spring(10, 0.55f), snap = new Spring(17, 0.22f), ripple = new Spring(8, 1), left = new Spring(9, 0.9f), right = new Spring(9, 0.9f),
        roof = new Spring(9, 0.9f), flare = new Spring(8, 0.7f), fast = new Spring(6, 1), legs = new Spring(5.2f, 0.3f);
    private float open, openO, wave, waveO, course, courseO;
    private double vx, vy, vz, was;
    private float turned;
    private boolean flying, hasCourse;
    private int color = GliderItem.CREAM;
    private boolean torn;

    public static GlidePose of(Player p) {
        return ((Holder) p).wingingit$pose();
    }

    void tick(Player p) {
        openO = open;
        waveO = wave;
        courseO = course;
        Glide g = Glide.of(p);
        boolean now = g.open();
        if (now && !flying) start(p);
        if (!now && flying && open > 0) GliderSounds.fold(p);
        flying = now;
        float next = Mth.clamp(open + (now ? STEP : -FOLD), 0, 1);
        if (next >= 1 && open < 1) {
            // the cloth goes taut: it shivers, and the body it caught swings through under the bar
            snap.kick(17);
            trail.kick(-110 - 6 * (float) Math.min(12, Math.hypot(vx, vz)));
            GliderSounds.snap(p);
        }
        open = next;
        if (open <= 0) return;
        if (g.stack().is(WingingIt.GLIDER)) {
            color = GliderItem.color(g.stack());
            torn = GliderItem.torn(g.stack());
        }

        GlidePhysics f = g.flight;
        Sky sky = ClientSky.of(p.level());
        double sx = (p.getX() - p.xo) * 20, sy = (p.getY() - p.yo) * 20, sz = (p.getZ() - p.zo) * 20, ease = f != null ? 0.7 : 0.4;
        vx += (sx - vx) * ease;
        vy += (sy - vy) * ease;
        vz += (sz - vz) * ease;
        double flat = Math.hypot(vx, vz), speed = f != null ? f.speed : Math.sqrt(flat * flat + vy * vy);
        float wantCourse = f != null ? (float) f.heading : flat > 1.5 ? (float) Math.toDegrees(Math.atan2(-vx, vz)) : course;
        if (!hasCourse) {
            course = courseO = wantCourse;
            hasCourse = true;
        }
        float swing = Mth.wrapDegrees(wantCourse - course);
        course += f != null ? swing : swing * 0.6f;
        turned += ((course - courseO) * 20 - turned) * 0.4f;

        float wantBank = f != null ? (float) f.bank(sky.rules().flight) : Mth.clamp(turned / 75 * 34, -40, 40);
        float wantNose = (float) Math.toDegrees(f != null ? f.path : Math.atan2(vy, Math.max(flat, 3)));
        double lift = f != null ? f.lift : now ? sky.lift(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), Glide.FIRE_RANGE)) : 0;
        bank.tick(wantBank);
        nose.tick(Mth.clamp(wantNose, -60, 35));

        float quick = (float) Mth.clamp((speed - 9) / 15, 0, 1), slow = (float) Mth.clamp((7.5 - speed) / 3, 0, 1);
        fast.tick(quick);
        double gain = Mth.clamp((speed - was) * 20, -40, 40);
        was = speed;
        flare.tick(now ? landing(p) : 0);
        // drag holds the body back when fast; losing speed swings it out in front
        trail.tick(12 + 30 * quick - 5 * slow + (float) gain * 1.1f - 34 * flare.value);
        legs.tick(trail.value);
        float push = f != null ? Mth.clamp(p.xxa, -1, 1) * -9 : 0;
        lean.tick(push + (wantBank - bank.value) * 0.55f);
        fill.tick((float) Mth.clamp(0.75 + 0.35 * quick - 0.5 * slow + lift * 0.22, 0.1, 1.9));
        snap.tick(0);
        double gust = sky.gust();
        ripple.tick((float) Mth.clamp(0.08 + slow * 0.8 + gust * 0.55 - quick * 0.06, 0, 1));
        wave += (float) ((5 + speed * 0.42 + 5 * ripple.value) * 0.05);
        if (f != null) GliderSounds.cloth(p, ripple.value, gust);
        room(p);
    }

    private void start(Player p) {
        hasCourse = false;
        vx = (p.getX() - p.xo) * 20;
        vy = (p.getY() - p.yo) * 20;
        vz = (p.getZ() - p.zo) * 20;
        was = Math.sqrt(vx * vx + vy * vy + vz * vz);
        turned = 0;
        if (open <= 0) {
            for (Spring s : new Spring[] {bank, nose, lean, snap, ripple, left, right, roof, flare, fast}) s.set(0);
            trail.set(4);
            legs.set(4);
            fill.set(0.2f);
        }
        GliderSounds.unfold(p);
    }

    /** 0..1: coming down on ground less than three blocks below, or braking by hand. */
    private float landing(Player p) {
        float brake = p instanceof net.minecraft.client.player.LocalPlayer && p.zza < 0 ? 0.55f : 0;
        if (vy > -0.3) return brake;
        Vec3 at = p.position();
        double ahead = Math.min(0.35, 2 / Math.max(1, -vy));
        HitResult hit = p.level().clip(new ClipContext(at.add(0, 0.2, 0), at.add(vx * ahead, -3, vz * ahead), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) return brake;
        return Math.max(brake, (float) Mth.clamp(1.25 - hit.getLocation().distanceTo(at) / 3, 0, 1));
    }

    /** The wing goes through nothing: a tip near rock folds up as far as it must, under a low roof the cloth lies flat. */
    private void room(Player p) {
        double yaw = Math.toRadians(course), rx = -Math.cos(yaw), rz = -Math.sin(yaw), fx = -Math.sin(yaw) * 0.55, fz = Math.cos(yaw) * 0.55;
        right.tick(tuck(p, rx, rz, fx, fz));
        left.tick(tuck(p, -rx, -rz, fx, fz));
        Vec3 head = p.position().add(0, 1.6, 0);
        roof.tick((float) Mth.clamp((1.45 - free(p, head, 0, 1.5, 0)) / 1.2, 0, 1));
    }

    private static float tuck(Player p, double x, double z, double fx, double fz) {
        Vec3 at = p.position().add(0, 2.35, 0);
        double free = Math.min(free(p, at.add(fx, 0, fz), x * 2, 0, z * 2), free(p, at.subtract(fx, 0, fz), x * 2, 0, z * 2));
        return (float) Mth.clamp((1.95 - free) / 1.25, 0, 1);
    }

    /** Blocks of free air that way, up to the length of the step. */
    private static double free(Player p, Vec3 at, double x, double y, double z) {
        HitResult hit = p.level().clip(new ClipContext(at, at.add(x, y, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? Math.sqrt(x * x + y * y + z * z) : hit.getLocation().distanceTo(at);
    }

    public boolean shown() {
        return open > 0 || openO > 0;
    }

    public Shown at(float partial) {
        return new Shown(Mth.lerp(partial, openO, open), bank.at(partial), nose.at(partial), trail.at(partial), lean.at(partial), fill.at(partial),
            snap.at(partial), ripple.at(partial), Mth.lerp(partial, waveO, wave), left.at(partial), right.at(partial), roof.at(partial),
            flare.at(partial), fast.at(partial), legs.at(partial) - trail.at(partial),
            Mth.lerp(partial, courseO, course), color, torn);
    }
}
