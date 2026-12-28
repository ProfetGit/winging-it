package io.github.profetgit.wingingit.selftest;

import com.mojang.authlib.GameProfile;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?}
import net.minecraft.world.InteractionHand;
//? if >=1.21 {
import net.minecraft.world.entity.player.PlayerSkin;
//?}
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A second flyer that only exists on this client: flies the real flight by script, so the tester can watch from anywhere. */
final class Pilot extends RemotePlayer {
    private static int next = 990_000;
    static Pilot now;
    private static float side, up, far;
    private static boolean fixed;
    private static Vec3 spot;

    /** What the script holds: where to look, forward (-1..1), sideways (left 1). */
    float yaw, pitch, forward, strafe;
    /** Extra lift the script gives. */
    double lift;
    /** Flies in formation: where it is after the next tick, whatever its flight says. */
    Vec3 led;

    private Pilot(Minecraft mc) {
        super(mc.level, new GameProfile(UUID.randomUUID(), "Pilot"));
        setId(next++);
    }

    /** Puts one there, falling, wing folded. */
    static Consumer<Minecraft> spawn(double x, double up, double z, float yaw, int dye) {
        return mc -> {
            gone().accept(mc);
            now = make(mc, x, Scenarios.ground + up, z, yaw, dye);
        };
    }

    static Pilot make(Minecraft mc, double x, double y, double z, float yaw, int dye) {
        Pilot p = new Pilot(mc);
        p.setPos(x, y, z);
        p.setOldPosAndRot();
        p.yaw = yaw;
        p.turn();
        ItemStack stack = new ItemStack(WingingIt.GLIDER);
        //? if >=26.1 {
        if (dye >= 0) stack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(dye));
        //?} else if >=1.20.5 {
        /*if (dye >= 0) stack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(dye, true));
        *///?} else {
        /*if (dye >= 0) stack.getOrCreateTagElement("display").putInt("color", dye);
        *///?}
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        mc.level.addEntity(p);
        return p;
    }

    static Consumer<Minecraft> gone() {
        return mc -> {
            if (now != null) mc.level.removeEntity(now.getId(), RemovalReason.DISCARDED);
            now = null;
        };
    }

    void open(double vx, double vy, double vz) {
        Glide g = Glide.of(this);
        g.set(true);
        g.flight = new GlidePhysics(vx, vy, vz, yaw);
    }

    void fold() {
        Glide.of(this).set(false);
    }

    private void turn() {
        setYRot(yaw);
        setXRot(pitch);
        yHeadRot = yaw;
    }

    @Override
    public void tick() {
        super.tick();
        turn();
        Glide g = Glide.of(this);
        GlidePhysics f = g.flight;
        Vec3 from = position();
        if (g.open() && f != null) {
            f.step(ClientSky.of(level()).rules().flight, new GlidePhysics.Input(pitch, yaw, forward, -strafe, false), new GlidePhysics.Air(lift));
            setPos(led != null ? led : from.add(f.vx * GlidePhysics.DT, f.vy * GlidePhysics.DT, f.vz * GlidePhysics.DT));
            if (getY() <= Scenarios.ground) {
                setPos(getX(), Scenarios.ground, getZ());
                fold();
                setOnGround(true);
            }
            setDeltaMovement(position().subtract(from));
        } else if (!onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(0.98, 0.98, 0.98).add(0, -0.08, 0));
            setPos(from.add(getDeltaMovement()));
        }
    }

    //? if >=1.21 {
    @Override
    public PlayerSkin getSkin() {
        return Minecraft.getInstance().player.getSkin();
    }
    //?} else {
    /*@Override
    public net.minecraft.resources.Identifier getSkinTextureLocation() {
        return Minecraft.getInstance().player.getSkinTextureLocation();
    }

    @Override
    public String getModelName() {
        return Minecraft.getInstance().player.getModelName();
    }
    *///?}

    /** The tester's eye rides along: {@code side} degrees round from behind, {@code up} degrees above, that far away. */
    static Consumer<Minecraft> ride(float side, float up, float far) {
        return mc -> {
            Pilot.side = side;
            Pilot.up = up;
            Pilot.far = far;
            fixed = false;
            follow(mc);
        };
    }

    /** The eye stays where it is and keeps the pilot in the middle. */
    static Consumer<Minecraft> stay(double x, double up, double z) {
        return mc -> {
            spot = new Vec3(x, Scenarios.ground + up, z);
            fixed = true;
            follow(mc);
        };
    }

    static void follow(Minecraft mc) {
        if (now == null) return;
        Vec3 at = now.position().add(0, 1.55, 0), eye;
        if (fixed) eye = spot;
        else {
            double a = Math.toRadians(now.yaw + side), e = Math.toRadians(up);
            eye = at.add(Math.sin(a) * Math.cos(e) * far, Math.sin(e) * far, -Math.cos(a) * Math.cos(e) * far);
        }
        Vec3 d = at.subtract(eye);
        mc.player.setPos(eye.x, eye.y - mc.player.getEyeHeight(), eye.z);
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }
}
