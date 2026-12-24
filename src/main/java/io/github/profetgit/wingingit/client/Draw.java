package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.wingingit.compat.Shaders;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=26.1 {
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
//?}
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * The one place that knows how this Minecraft version takes geometry. Everything the mod draws goes through here, so a
 * port changes this file and the mixins that make one.
 */
public final class Draw {
    /** Fills in the corners of quads. */
    public interface Shape {
        void draw(Quads out);
    }

    /** One corner at a time, four to a quad. */
    public interface Quads {
        void corner(float x, float y, float z, float u, float v, int argb, int light, float nx, float ny, float nz);
    }

    public final PoseStack pose;
    private final SubmitNodeCollector collector;

    public Draw(PoseStack pose, SubmitNodeCollector collector) {
        this.pose = pose;
        this.collector = collector;
    }

    /** Solid pixels with holes, lit like an entity, both sides. */
    public void cutout(Identifier texture, Shape shape) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, buffer) -> shape.draw(quads(p, buffer)));
    }

    /** See-through and unshaded: its brightness is what the colours say, also under shader packs. Drawn after water. */
    public void glow(Identifier texture, Shape shape) {
        SubmitNodeCollector.CustomGeometryRenderer r = (p, buffer) -> shape.draw(quads(p, buffer));
        // the first kind keeps clouds behind it from painting over it; a shader pack would shade it, so there the glowing kind
        var type = Shaders.on() ? RenderTypes.entityTranslucentEmissive(texture) : RenderTypes.entityTranslucent(texture, false);
        //? if >=26.1 {
        if (collector instanceof SubmitNodeStorage storage) {
            storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.last().copy(), type, r));
        } else {
            collector.submitCustomGeometry(pose, type, r);
        }
        //?} else {
        /*// the caller draws these after the terrain
        collector.submitCustomGeometry(pose, type, r);
        *///?}
    }

    private static Quads quads(PoseStack.Pose p, VertexConsumer buffer) {
        //? if >=1.21 {
        return (x, y, z, u, v, argb, light, nx, ny, nz) -> buffer.addVertex(p, x, y, z).setColor(argb).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        //?} else {
        /*return (x, y, z, u, v, argb, light, nx, ny, nz) -> buffer.vertex(p.pose(), x, y, z).color(argb).uv(u, v)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(p.normal(), nx, ny, nz).endVertex();
        *///?}
    }
}
