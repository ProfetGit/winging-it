package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.wingingit.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Your own view: both hands on the bar and the front edge of the wing along the top. */
public final class FirstPerson {
    /** Where the bar sits before the eye, how far the wing tips forward so its front edge comes into view, and its share of the bank. */
    static final float UP = 0.70f, AHEAD = 1.1f, TIP = 24, LEAN = 0.24f, AHEAD_OF = 0.35f;

    private FirstPerson() {}

    /** While the bundle is on its way up (or down again), the game's own hand carries it out of the top of the view. */
    public static float carry(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !GlidePose.of(p).shown()) return 0;
        GlidePose.Shown s = GlidePose.of(p).at(partial);
        return s.cloth() > 0 ? 0 : s.arms() * 1.1f;
    }

    /** Whether the wing is in your own view now. */
    public static boolean flying(float partial) {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && GlidePose.of(p).shown() && GlidePose.of(p).own(partial).cloth() > 0;
    }

    /** True when the glider took the place of the game's own hands. */
    public static boolean submit(PoseStack ps, SubmitNodeCollector collector, AvatarRenderState state, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !GlidePose.of(p).shown()) return false;
        GlidePose.Shown s = GlidePose.of(p).own(partial);
        if (s.cloth() <= 0) return false;
        draw(ps, collector, state, mc.getEntityRenderDispatcher().getRenderer(state), s, (float) Config.get().view.wing);
        return true;
    }

    /** The wing and both arms as you see them, {@code share} of it in view: at 0 all of it stays above. */
    public static void draw(PoseStack ps, SubmitNodeCollector collector, AvatarRenderState state, AvatarRenderer<?> r, GlidePose.Shown s, float share) {
        if (share <= 0) return;
        float a = s.up(), sway = (float) Math.sin(s.wave() * 0.4f);
        ps.pushPose();
        // comes in from above, leans into the turn
        ps.translate(0, 0.5f * (1 - a) + 0.45f * (1 - share) + 0.006f * sway + 0.02f * s.snap() + s.rise() * a, 0.02f * s.snap());
        // in a barrel roll the wing goes ahead of the view, and comes back after it
        ps.rotateDegrees(Axis.ZP, -s.tilt());
        ps.pushPose();
        ps.translate(0, UP, -AHEAD);
        ps.rotateDegrees(Axis.XP, -TIP + s.nose() * 0.12f);
        GliderMesh.draw(new Draw(ps, collector), s, state.lightCoords);
        ps.popPose();
        if (!state.isInvisible) {
            arm(ps, collector, state, r, 1);
            arm(ps, collector, state, r, -1);
        }
        ps.popPose();
    }

    private static void arm(PoseStack ps, SubmitNodeCollector collector, AvatarRenderState state, AvatarRenderer<?> r, int side) {
        Vector3f hand = new Vector3f(side * 0.375f, UP + 0.02f, -AHEAD + 0.01f), shoulder = new Vector3f(side * 0.50f, 0.50f, 0);
        Vector3f along = new Vector3f(hand).sub(shoulder).normalize();
        ps.pushPose();
        ps.translate(hand.x, hand.y, hand.z);
        ps.rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), along));
        ps.rotateDegrees(Axis.YP, 180);
        // the arm part hangs from its shoulder joint with the hand 10 pixels down: bring the hand to the bar
        ps.translate(side * 6 / 16f, -11 / 16f, 0);
        if (side > 0) r.renderRightHand(ps, collector, state.lightCoords, state.skin.body().texturePath(), state.showRightSleeve);
        else r.renderLeftHand(ps, collector, state.lightCoords, state.skin.body().texturePath(), state.showLeftSleeve);
        ps.popPose();
    }
}
