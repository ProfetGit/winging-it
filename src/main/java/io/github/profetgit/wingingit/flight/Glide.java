package io.github.profetgit.wingingit.flight;

import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.wind.Fires;
import io.github.profetgit.wingingit.wind.Sky;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One player's glider, on whichever side: open or not, for how long, and what each side keeps about it. */
public final class Glide {
    /** Mixed into every player. */
    public interface Holder {
        Glide wingingit$glide();
    }

    /** Ticks before a folded glider opens again. */
    public static final int REOPEN = 6;
    /** How far around the player campfires matter for the flight. */
    public static final int FIRE_RANGE = 24;

    private boolean open;
    /** Ticks since it opened, or since it folded. */
    public int ticks = 1000;
    public int wait;
    public final Fires fires = new Fires();
    /** The flight itself: only for the player at this computer. */
    public @Nullable GlidePhysics flight;
    /** Server: what the flight is allowed to gain. */
    public final GlideWatch watch = new GlideWatch();

    public static Glide of(Player player) {
        return ((Holder) player).wingingit$glide();
    }

    public boolean open() {
        return open;
    }

    public void set(boolean open) {
        if (this.open == open) return;
        this.open = open;
        ticks = 0;
        wait = open ? 0 : REOPEN;
        if (!open) flight = null;
        watch.reset();
    }

    public void tick() {
        if (ticks < 1000) ticks++;
        if (wait > 0) wait--;
    }

    /** True once the wing carries: from here on the fall is forgotten. */
    public boolean caught() {
        return open && ticks * GlidePhysics.DT >= GlidePhysics.UNFOLD + GlidePhysics.CATCH;
    }

    public static boolean held(Player p) {
        return p.getMainHandItem().is(WingingIt.GLIDER) || p.getOffhandItem().is(WingingIt.GLIDER);
    }

    /** Anything that folds an open glider or keeps it from opening, the ground aside. */
    public static boolean barred(Player p) {
        return !p.isAlive() || p.isSpectator() || !held(p) || p.isInWater() || p.isInLava() || p.isPassenger() || p.onClimbable()
            || p.isSleeping() || p.getAbilities().flying || p.isFallFlying() || p.hasEffect(MobEffects.LEVITATION);
    }

    /** Two blocks of air below (here, or where the jump is going), or air that rises at the feet. */
    public static boolean room(Player p, Sky sky, Glide g, double blocks, Vec3 going) {
        AABB feet = new AABB(p.getX() - 0.1, p.getY() - blocks, p.getZ() - 0.1, p.getX() + 0.1, p.getY() + 0.1, p.getZ() + 0.1);
        if (p.level().noCollision(p, feet) || p.level().noCollision(p, feet.move(going.x * 8, 0, going.z * 8))) return true;
        return sky.fire(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), FIRE_RANGE)) > 1;
    }
}
