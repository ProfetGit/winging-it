package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** The open wing over a player, its bar in the raised hands. */
public final class GliderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Degrees the body trails behind the wing. */
    static final float TRAIL = 16;
    /** Height of the bar over the feet, blocks, in the player's own scale. */
    static final float BAR = 1.86f;

    public GliderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        if (s == null || state.isInvisible) return;
        ps.pushPose();
        // model space hangs upside down with the feet at 1.5: raised hands close at -0.5
        ps.translate(0, -0.5f, 0);
        ps.scale(-1, -1, 1);
        ps.rotateDegrees(Axis.XP, TRAIL * s.open());
        ps.translate(0, -0.03f, 0);
        GliderMesh.draw(new Draw(ps, collector), s.open(), light);
        ps.popPose();
    }

    /** Tilts the whole player with the wing, about the bar. */
    public static void tilt(PoseStack ps, GlidePose.Shown s, float scale) {
        float a = s.open() * s.open() * (3 - 2 * s.open());
        ps.translate(0, BAR * scale, 0);
        ps.rotateDegrees(Axis.ZP, -s.bank() * a);
        ps.rotateDegrees(Axis.XP, (s.nose() * 0.8f - TRAIL) * a);
        ps.translate(0, -BAR * scale, 0);
    }

    /** Arms up on the bar, legs trailing. */
    public static void pose(PlayerModel m, GlidePose.Shown s) {
        float a = s.open() * s.open() * (3 - 2 * s.open());
        float sway = (float) Math.sin(s.sway() * 2.1f), other = (float) Math.sin(s.sway() * 1.6f + 1.3f);
        set(m.rightArm, a, -3.10f, 0, 0.06f);
        set(m.leftArm, a, -3.10f, 0, -0.06f);
        set(m.rightLeg, a, 0.22f + 0.06f * sway, 0, 0.04f + 0.02f * other);
        set(m.leftLeg, a, 0.30f + 0.06f * other, 0, -0.04f + 0.02f * sway);
        m.body.xRot *= 1 - a;
    }

    private static void set(net.minecraft.client.model.geom.ModelPart part, float a, float x, float y, float z) {
        part.xRot += (x - part.xRot) * a;
        part.yRot += (y - part.yRot) * a;
        part.zRot += (z - part.zRot) * a;
    }
}
