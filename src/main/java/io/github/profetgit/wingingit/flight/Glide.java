package io.github.profetgit.wingingit.flight;

import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.item.GliderItem;
import io.github.profetgit.wingingit.wind.Fires;
import io.github.profetgit.wingingit.wind.Sky;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
    /** The same after a hard hit. */
    public static final int REOPEN_HIT = 20;
    /** How far around the player campfires matter for the flight. */
    public static final int FIRE_RANGE = 24;

    private final Player player;
    private boolean open;
    /** The hand the open glider is flown with, and the hotbar slot it was opened on. */
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private int slot;
    /** Ticks since it opened, or since it folded. */
    public int ticks = 1000;
    public int wait;
    public final Fires fires = new Fires();
    /** The flight itself: only for the player at this computer. */
    public @Nullable GlidePhysics flight;
    /** Server: ticks in a row it seems to stand on the ground or in water, and the tick of the last roll. */
    public int down, rolled = -100;
    /** Server: ticks flown towards the next point of wear. */
    public int air;
    /** Server: ticks of safe falling left after rejoining mid-flight. */
    public int grace;
    /** Server: the height last stood at, NaN after being moved. */
    public double ground = Double.NaN;
    /** Server: what the flight is allowed to gain. */
    public final GlideWatch watch = new GlideWatch();

    public Glide(Player player) {
        this.player = player;
    }

    public static Glide of(Player player) {
        return ((Holder) player).wingingit$glide();
    }

    public boolean open() {
        return open;
    }

    public void set(boolean open) {
        if (this.open == open) return;
        this.open = open;
        if (open) {
            InteractionHand ready = ready(player);
            hand = ready != null ? ready : player.getMainHandItem().is(WingingIt.GLIDER) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            slot = player.getInventory().getSelectedSlot();
        }
        ticks = down = 0;
        wait = open ? 0 : REOPEN;
        if (!open) flight = null;
        watch.reset();
    }

    /** The glider being flown. */
    public ItemStack stack() {
        return player.getItemInHand(hand);
    }

    /** The hotbar slot changed, or the glider left the hand it was flown with. */
    private boolean letGo() {
        return open && (slot != player.getInventory().getSelectedSlot() || !stack().is(WingingIt.GLIDER));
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

    /** The hand holding a glider that can be opened, the main hand first; null when there is none or it is torn. */
    public static @Nullable InteractionHand ready(Player p) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(h);
            if (s.is(WingingIt.GLIDER) && !GliderItem.torn(s)) return h;
        }
        return null;
    }

    /** Anything that folds an open glider or keeps it from opening, the ground aside. */
    public static boolean barred(Player p) {
        return p.isInWater() || p.isInLava() || grounded(p);
    }

    /** The same without water and lava, which a fast flight may brush. */
    public static boolean grounded(Player p) {
        return !p.isAlive() || p.isSpectator() || !held(p) || p.isPassenger() || p.onClimbable()
            || p.isSleeping() || p.getAbilities().flying || p.isFallFlying() || p.hasEffect(MobEffects.LEVITATION)
            || of(p).letGo();
    }

    /** Two blocks of air below (here, or where the jump is going), or air that rises at the feet. */
    public static boolean room(Player p, Sky sky, Glide g, double blocks, Vec3 going) {
        AABB feet = new AABB(p.getX() - 0.1, p.getY() - blocks, p.getZ() - 0.1, p.getX() + 0.1, p.getY() + 0.1, p.getZ() + 0.1);
        if (p.level().noCollision(p, feet) || p.level().noCollision(p, feet.move(going.x * 8, 0, going.z * 8))) return true;
        return Math.max(sky.hot(p.getX(), p.getY(), p.getZ()), sky.fire(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), FIRE_RANGE))) > 1;
    }
}
