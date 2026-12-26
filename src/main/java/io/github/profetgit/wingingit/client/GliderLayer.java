package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
//? if >=26.1 {
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.player.PlayerModel;
//?} else {
/*import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** The open wing over a player, its bar in the raised hands. */
//? if >=26.1 {
public final class GliderLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
//?} else {
/*public final class GliderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
*///?}
    /** How much of the flight path the wing tips with. */
    static final float NOSE = 0.8f;
    /** Height of the bar over the feet, blocks, in the player's own scale. */
    static final float BAR = 1.86f;
    /** From here on other players' wings are drawn without the sides turned away, blocks. */
    private static final float FAR = 8;

    //? if >=26.1 {
    public GliderLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        if (s == null || s.cloth() <= 0) return;
        var me = Minecraft.getInstance().player;
        wing(ps, collector, light, s, state.distanceToCameraSq > FAR * FAR && (me == null || state.id != me.getId()));
    }
    //?} else {
    /*public GliderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbPos, float limbSpeed, float partial,
                       float age, float yRot, float xRot) {
        if (!GlidePose.of(p).shown()) return;
        GlidePose.Shown s = GlidePose.of(p).at(partial);
        if (s.cloth() <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        wing(ps, new SubmitNodeCollector(buffers), light, s, p != mc.player && mc.getEntityRenderDispatcher().distanceToSqr(p) > FAR * FAR);
    }
    *///?}

    /** The wing in the model's own space. {@code far}: see {@link GliderMesh#draw}. */
    public static void wing(PoseStack ps, SubmitNodeCollector collector, int light, GlidePose.Shown s, boolean far) {
        ps.pushPose();
        // model space hangs upside down with the feet at 1.5: raised hands close at -0.5
        ps.translate(0, -0.5f, 0);
        ps.scale(-1, -1, 1);
        // the body swings under the bar; the wing keeps its own way
        float a = s.up();
        ps.rotateDegrees(Axis.XP, -pitch(s) * a);
        ps.rotateDegrees(Axis.ZP, -s.lean() * a);
        ps.rotateDegrees(Axis.XP, s.nose() * NOSE * a);
        ps.translate(0, -0.03f, 0);
        GliderMesh.draw(new Draw(ps, collector), s, light, far);
        ps.popPose();
    }

    /** The body's own tilt, degrees: below zero the feet are behind. */
    private static float pitch(GlidePose.Shown s) {
        return s.nose() * NOSE - s.trail();
    }

    /** Swings the whole player about the bar in their hands. */
    public static void tilt(PoseStack ps, GlidePose.Shown s, float scale) {
        float a = s.up();
        ps.translate(0, BAR * scale, 0);
        ps.rotateDegrees(Axis.ZP, (s.lean() - s.bank() - s.spin()) * a);
        ps.rotateDegrees(Axis.XP, pitch(s) * a);
        ps.translate(0, -BAR * scale, 0);
    }

    /** Turns the bundle in one hand to lie across both. The hand's own axes: x to the player's right, y ahead, z up the arm. */
    public static void across(PoseStack ps, GlidePose.Shown s, HumanoidArm arm) {
        float a = s.across(), side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (a <= 0) return;
        ps.translate(-0.375f * side * a, 0, 0);
        ps.rotateDegrees(Axis.ZP, 90 * side * a);
    }

    /**
     * Arms up on the bar, legs trailing, eyes on the way ahead. Whatever a pack made of the body before (leaning, bobbing,
     * a fall) is undone as far as the pose goes. {@code down} and {@code side}: where the player looks, degrees.
     */
    public static void pose(PlayerModel m, GlidePose.Shown s, float down, float side) {
        float a = s.up(), slow = 1 - s.fast(), rad = (float) (Math.PI / 180);
        float one = Mth.sin(s.wave() * 0.37f), two = Mth.sin(s.wave() * 0.29f + 1.3f);
        float hands = s.arms();
        //? if >=26.1 {
        set(m.root(), a, 0, 0, 0);
        //?}
        set(m.rightArm, hands, -3.10f, 0, 0.06f);
        set(m.leftArm, hands, -3.10f, 0, -0.06f);
        float lag = Mth.clamp(s.legs(), -40, 40) * 0.8f * rad, reach = s.flare();
        set(m.rightLeg, a, 0.10f + lag + 0.10f * one * slow - 0.95f * reach, 0, 0.05f + 0.03f * two * slow + s.lean() * 0.012f * (0.4f + 0.6f * slow));
        set(m.leftLeg, a, 0.17f + lag + 0.10f * two * slow - 0.62f * reach, 0, -0.05f + 0.03f * one * slow + s.lean() * 0.012f * (0.4f + 0.6f * slow));
        set(m.body, a, 0, 0, 0);
        // the neck makes up for most of the body's tilt
        set(m.head, a, Mth.clamp(down * rad + pitch(s) * 0.9f * a * rad, -1.45f, 1.2f), side * rad, (s.bank() - s.lean()) * 0.45f * a * rad);
    }

    private static void set(ModelPart part, float a, float x, float y, float z) {
        rest(part, a);
        part.xRot += (x - part.xRot) * a;
        part.yRot += (y - part.yRot) * a;
        part.zRot += (z - part.zRot) * a;
    }

    /** Back to where the part sits on the body, at its own size. */
    private static void rest(ModelPart part, float a) {
        PartPose home = part.getInitialPose();
        //? if >=26.1 {
        part.x += (home.x() - part.x) * a;
        part.y += (home.y() - part.y) * a;
        part.z += (home.z() - part.z) * a;
        //?} else {
        /*part.x += (home.x - part.x) * a;
        part.y += (home.y - part.y) * a;
        part.z += (home.z - part.z) * a;
        *///?}
        part.xScale += (1 - part.xScale) * a;
        part.yScale += (1 - part.yScale) * a;
        part.zScale += (1 - part.zScale) * a;
    }
}
