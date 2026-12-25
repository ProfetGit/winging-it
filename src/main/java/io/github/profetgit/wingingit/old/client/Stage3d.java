package io.github.profetgit.wingingit.old.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The 3D window of the settings previews where the screen draws at once: the same calls as
 * {@code client.settings.Stage3d} of the newest game, straight into the screen.
 */
public final class Stage3d {
    /** Draws in GUI pixels of the window: origin top left, y down, or in camera space after {@link #perspective}. */
    public interface Painter {
        void paint(PoseStack ps, SubmitNodeCollector out);
    }

    public interface Quad {
        void corner(float x, float y, float z, float u, float v, int argb);
    }

    /** The window being painted, in screen pixels of the GUI. */
    private static int x0, y0, x1, y1;
    private static boolean projected;

    private Stage3d() {}

    public static void register() {}

    public static void submit(Gfx g, int x, int y, int w, int h, Painter painter) {
        Matrix4f at = g.g.pose().last().pose();
        Vector3f a = at.transformPosition(new Vector3f(x, y, 0)), b = at.transformPosition(new Vector3f(x + w, y + h, 0));
        x0 = (int) Math.floor(a.x);
        y0 = (int) Math.floor(a.y);
        x1 = (int) Math.ceil(b.x);
        y1 = (int) Math.ceil(b.y);
        g.g.flush();
        g.g.enableScissor(x0, y0, x1, y1);
        depthClear();
        PoseStack ps = g.g.pose();
        ps.pushPose();
        ps.translate(x, y, 0);
        ps.scale(1, 1, -1);
        Lighting.setupForEntityInInventory();
        painter.paint(ps, new SubmitNodeCollector(g.g.bufferSource()));
        g.g.flush();
        ps.popPose();
        restore();
        // what comes after lies on top, not inside the window's depth
        depthClear();
        g.g.disableScissor();
        Lighting.setupFor3DItems();
    }

    private static void depthClear() {
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }

    /** Swaps the flat view of the window for an eye looking down -z with a vertical field of view. */
    public static void perspective(PoseStack ps, float fov) {
        Window window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.viewport((int) Math.round(x0 * scale), window.getHeight() - (int) Math.round(y1 * scale),
            (int) Math.round((x1 - x0) * scale), (int) Math.round((y1 - y0) * scale));
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective((float) Math.toRadians(fov), (float) (x1 - x0) / (y1 - y0), 0.05f, 200),
            VertexSorting.DISTANCE_TO_ORIGIN);
        //? if >=1.21 {
        RenderSystem.getModelViewStack().pushMatrix();
        RenderSystem.getModelViewStack().identity();
        //?} else {
        /*RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().setIdentity();
        *///?}
        RenderSystem.applyModelViewMatrix();
        projected = true;
        ps.setIdentity();
    }

    private static void restore() {
        if (!projected) return;
        projected = false;
        //? if >=1.21 {
        RenderSystem.getModelViewStack().popMatrix();
        //?} else {
        /*RenderSystem.getModelViewStack().popPose();
        *///?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        Window window = Minecraft.getInstance().getWindow();
        RenderSystem.viewport(0, 0, window.getWidth(), window.getHeight());
    }

    public static AvatarRenderState playerState() {
        AvatarRenderState s = new AvatarRenderState();
        s.skin = skin();
        s.lightCoords = 0xF000F0;
        return s;
    }

    private static AvatarRenderState.Skin skin() {
        Minecraft mc = Minecraft.getInstance();
        //? if >=1.21 {
        var skin = mc.player != null ? mc.player.getSkin() : mc.getSkinManager().getInsecureSkin(mc.getGameProfile());
        return skin(skin.texture(), skin.model().id().equals("slim"));
        //?} else {
        /*if (mc.player != null) return skin(mc.player.getSkinTextureLocation(), mc.player.getModelName().equals("slim"));
        var profile = mc.getUser().getGameProfile();
        var id = net.minecraft.core.UUIDUtil.getOrCreatePlayerUUID(profile);
        ResourceLocation texture = mc.getSkinManager().getInsecureSkinLocation(profile);
        boolean own = !texture.equals(DefaultPlayerSkin.getDefaultSkin(id));
        return skin(texture, !own && DefaultPlayerSkin.getSkinModelName(id).equals("slim"));
        *///?}
    }

    private static AvatarRenderState.Skin skin(ResourceLocation texture, boolean slim) {
        return new AvatarRenderState.Skin(new AvatarRenderState.Body(texture), slim);
    }

    /** Puts a player at the pose's origin (blocks, y up), in the pose the game would draw. */
    public static void player(PoseStack ps, SubmitNodeCollector out, AvatarRenderState state) {
        GlidePose.Shown glide = state.getData(GlidePose.KEY);
        PlayerModel<LivingEntity> m = HandRenderer.model(state.skin.slim());
        for (var part : new net.minecraft.client.model.geom.ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) {
            part.resetPose();
            part.visible = true;
        }
        float walk = state.walkAnimationPos * 0.6662f, speed = state.walkAnimationSpeed, age = state.ageInTicks;
        m.rightArm.xRot = Mth.cos(walk + Mth.PI) * speed;
        m.leftArm.xRot = Mth.cos(walk) * speed;
        m.rightLeg.xRot = Mth.cos(walk) * 1.4f * speed;
        m.leftLeg.xRot = Mth.cos(walk + Mth.PI) * 1.4f * speed;
        m.rightArm.zRot += Mth.cos(age * 0.09f) * 0.05f + 0.05f;
        m.leftArm.zRot -= Mth.cos(age * 0.09f) * 0.05f + 0.05f;
        m.rightArm.xRot += Mth.sin(age * 0.067f) * 0.05f;
        m.leftArm.xRot -= Mth.sin(age * 0.067f) * 0.05f;
        if (glide != null) GliderLayer.pose(m, glide, 0, 0);
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
        m.hat.visible = m.jacket.visible = m.rightSleeve.visible = m.leftSleeve.visible = m.rightPants.visible = m.leftPants.visible = true;
        m.young = false;

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180 - state.bodyRot));
        if (glide != null) GliderLayer.tilt(ps, glide, 1);
        ps.scale(-1, -1, 1);
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        ps.translate(0, -1.501f, 0);
        var buffer = out.buffers().getBuffer(RenderType.entityTranslucent(state.skin.body().texturePath()));
        //? if >=1.21 {
        m.renderToBuffer(ps, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY);
        //?} else {
        /*m.renderToBuffer(ps, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        *///?}
        if (glide != null && glide.cloth() > 0) GliderLayer.wing(ps, out, state.lightCoords, glide, false);
        ps.popPose();
    }

    /** See-through quads at full brightness with no shading: the wind lines. */
    public static void flat(PoseStack ps, SubmitNodeCollector out, ResourceLocation texture, java.util.function.Consumer<Quad> shape) {
        out.submitCustomGeometry(ps, RenderTypes.text(texture), (p, buffer) -> shape.accept(
            //? if >=1.21 {
            (x, y, z, u, v, argb) -> buffer.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setLight(0xF000F0)));
            //?} else {
            /*(x, y, z, u, v, argb) -> buffer.vertex(p.pose(), x, y, z).color(argb).uv(u, v).uv2(0xF000F0).endVertex()));
            *///?}
    }
}
