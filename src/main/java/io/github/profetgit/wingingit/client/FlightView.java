package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * What the flight does to your own view: it leans into a turn, goes round with a barrel roll, sinks when a swoop presses
 * you down and floats up over its top. The player's {@code view.lean} rules all of it; at 0 the camera is the game's own.
 */
public final class FlightView {
    /** The share of the wing's bank the view takes, in your own eyes and from outside. */
    public static final float OWN = 0.30f, OUTSIDE = 0.16f;
    /** Blocks the eyes move for each block per second squared, and the most they do. */
    private static final float PRESS = 0.0042f, MOST = 0.24f;
    /** From outside the camera falls back this share when fast. */
    private static final float BEHIND = 0.2f;

    private static final Spring lean = new Spring(7.5f, 0.9f), eye = new Spring(9, 0.5f), back = new Spring(3.5f, 1);
    private static double was;
    private static float hop;
    private static boolean flying;

    /** Ticks out and back in; the share of the full distance it starts at, so it is never inside your head. */
    private static final float OUT = 14, IN = 9, FIRST = 0.3f;
    /** Whether the camera is out because of us, and how far along, 0..1. */
    private static boolean chasing, taken;
    private static float out, outO;

    private FlightView() {}

    static void tick(LocalPlayer p) {
        Glide g = Glide.of(p);
        GlidePhysics f = g.flight;
        boolean now = g.open() && f != null;
        double vy = now ? f.vy : p.getDeltaMovement().y * 20;
        // landing presses once more; walking about afterwards does nothing
        float press = now || flying ? Mth.clamp((float) (was - vy) * 20 * PRESS, -MOST, MOST * 0.7f) : 0;
        was = vy;
        flying = now;
        chase(now);
        lean.tick(now ? (float) f.bank(ClientSky.of(p.level()).rules().flight) : 0);
        eye.tick(press);
        eye.value -= hop;
        hop = 0;
        back.tick(now ? (float) Mth.clamp((f.speed - 11) / 18, 0, 1) : 0);
    }

    /** Takes the camera out while you glide, if asked to, and hands it back. Pressing the view key takes over. */
    private static void chase(boolean gliding) {
        var options = Minecraft.getInstance().options;
        boolean wanted = gliding && Config.get().view.chase;
        outO = out;
        if (chasing && options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            chasing = false;
        } else if (!chasing && wanted && !taken && options.getCameraType() == CameraType.FIRST_PERSON) {
            chasing = true;
            out = outO = 0;
            options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        taken = wanted;
        if (!chasing) return;
        out = Mth.clamp(out + (wanted ? 1 / OUT : -1 / IN), 0, 1);
        if (!wanted && outO <= 0) {
            chasing = false;
            options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    /** A barrel roll came round still turning this fast, degrees a second: the view sways on and settles. */
    static void rolled(float rate) {
        if (share() > 0.2f) lean.kick(rate / (OWN * share()));
    }

    /** Went up over a ledge in one tick: the eyes follow smoothly. */
    static void hopped(double up) {
        hop += (float) up;
    }

    private static float share() {
        return (float) Config.get().view.lean;
    }

    /** Degrees the view rolls, right side down. */
    public static float roll(LocalPlayer p, float partial, boolean own) {
        float share = share();
        if (share <= 0) return 0;
        // half round would be worse than none, so a barrel roll goes all the way or stays out
        float spin = own ? GlidePose.of(p).spin(partial) : 0;
        return lean.at(partial) * (own ? OWN : OUTSIDE) * share + spin;
    }

    /** Blocks the eyes are off their place, up is positive. A ledge is always smoothed. */
    public static float eye(float partial) {
        return eye.at(partial) * Math.max(0.35f, share());
    }

    /** How much further off the camera follows from outside. */
    public static float back(float partial) {
        float far = 1 + BEHIND * back.at(partial) * share();
        if (!chasing) return far;
        float t = Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), outO, out);
        return far * Mth.lerp(t * t * (3 - 2 * t), FIRST, 1);
    }
}
