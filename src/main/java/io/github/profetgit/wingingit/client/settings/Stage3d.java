package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.profetsettings.Gfx;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/**
 * A 3D window inside the settings screen, so the previews draw the real player, wing and blocks. With {@link Draw} of
 * the client package, the only part of the settings that knows how this Minecraft version renders.
 */
final class Stage3d {
    /** Draws in GUI pixels of the window: origin top left, y down, or in camera space after {@link #perspective}. */
    interface Painter {
        void paint(PoseStack ps, SubmitNodeCollector out);
    }

    private record State(int x0, int y0, int x1, int y1, float k, float dx, float dy, Painter painter,
                         @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
        @Override
        public float scale() {
            return 1;
        }
    }

    private static @Nullable ProjectionMatrixBuffer eye;
    /** The window being painted, width over height. */
    private static float aspect = 1;

    private Stage3d() {}

    static void register() {
        PictureInPictureRendererRegistry.register(context -> new Renderer());
    }

    static void submit(Gfx g, int x, int y, int w, int h, Painter painter) {
        var pose = new Matrix3x2f(g.g.pose());
        Vector2f a = pose.transformPosition(new Vector2f(x, y)), b = pose.transformPosition(new Vector2f(x + w, y + h));
        int x0 = (int) Math.floor(a.x), y0 = (int) Math.floor(a.y), x1 = (int) Math.ceil(b.x), y1 = (int) Math.ceil(b.y);
        ScreenRectangle scissor = g.g.scissorStack.peek();
        g.g.guiRenderState.addPicturesInPictureState(new State(x0, y0, x1, y1, (b.x - a.x) / w, a.x - x0, a.y - y0, painter, scissor,
            PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissor)));
    }

    /** Swaps the flat view of the window for an eye looking down -z with a vertical field of view. */
    static void perspective(PoseStack ps, float fov) {
        if (eye == null) eye = new ProjectionMatrixBuffer("Winging It preview");
        Projection p = new Projection();
        p.setupPerspective(0.05f, 200, fov, aspect, 1);
        RenderSystem.setProjectionMatrix(eye.getBuffer(p), ProjectionType.PERSPECTIVE);
        RenderSystem.getModelViewStack().identity();
        ps.setIdentity();
    }

    /** Puts a player at the pose's origin (blocks, y up), in the pose the game would draw. */
    static void player(PoseStack ps, SubmitNodeCollector out, AvatarRenderState state) {
        Minecraft.getInstance().getEntityRenderDispatcher().submit(state, new CameraRenderState(), 0, 0, 0, ps, out);
    }

    static AvatarRenderState playerState() {
        AvatarRenderState s = new AvatarRenderState();
        s.entityType = EntityTypes.PLAYER;
        s.skin = skin();
        s.lightCoords = 0xF000F0;
        s.boundingBoxWidth = 0.6f;
        s.boundingBoxHeight = 1.8f;
        s.eyeHeight = 1.62f;
        return s;
    }

    private static java.util.function.@Nullable Supplier<PlayerSkin> lookup;

    static PlayerSkin skin() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getSkin();
        if (lookup == null) lookup = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
        return lookup.get();
    }

    /** See-through quads at full brightness with no shading: the wind lines. */
    static void flat(PoseStack ps, SubmitNodeCollector out, Identifier texture, java.util.function.Consumer<Quad> shape) {
        out.submitCustomGeometry(ps, RenderTypes.text(texture), (p, buffer) -> shape.accept(
            (x, y, z, u, v, argb) -> buffer.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setLight(0xF000F0)));
    }

    interface Quad {
        void corner(float x, float y, float z, float u, float v, int argb);
    }

    private static final class Renderer extends PictureInPictureRenderer<State> {
        @Override
        public Class<State> getRenderStateClass() {
            return State.class;
        }

        @Override
        protected void renderToTexture(State s, PoseStack ps, SubmitNodeCollector out) {
            Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            aspect = (float) (s.x1 - s.x0) / (s.y1 - s.y0);
            ps.translate(-(s.x1 - s.x0) / 2f + s.dx, s.dy, 0);
            ps.scale(s.k, s.k, s.k);
            s.painter.paint(ps, out);
        }

        @Override
        protected float getTranslateY(int height, int guiScale) {
            return 0;
        }

        @Override
        protected String getTextureLabel() {
            return "wingingit preview";
        }
    }
}
