package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.wingingit.compat.Shaders;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The one place that knows how this Minecraft version takes geometry. Everything the mod draws goes through here, so a
 * port changes this file and the mixins that make one.
 */
public final class Draw {
    /** Fills in the corners of quads. */
    public interface Shape {
        void draw(Quads out);
    }

    /** Four corners to a quad. Moves them itself and hands them over in one go: many wings at once stay cheap. */
    public static final class Quads {
        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private final Vector3f at = new Vector3f(), normal = new Vector3f();

        private Quads(PoseStack.Pose pose, VertexConsumer buffer) {
            this.pose = pose;
            this.buffer = buffer;
        }

        /** Where the camera is as the shape sees it. Only true in the world, not on a screen. */
        public Vector3f eye() {
            return new Matrix4f(pose.pose()).invertAffine().getTranslation(new Vector3f());
        }

        public void corner(float x, float y, float z, float u, float v, int argb, int light, float nx, float ny, float nz) {
            pose.transformNormal(nx, ny, nz, normal);
            put(x, y, z, u, v, argb, light);
        }

        /** Four times x, y, z, u, v. */
        public void quad(float[] c, int argb, int light, float nx, float ny, float nz) {
            pose.transformNormal(nx, ny, nz, normal);
            for (int k = 0; k < 20; k += 5) put(c[k], c[k + 1], c[k + 2], c[k + 3], c[k + 4], argb, light);
        }

        private void put(float x, float y, float z, float u, float v, int argb, int light) {
            pose.pose().transformPosition(x, y, z, at);
            buffer.addVertex(at.x, at.y, at.z, argb, u, v, OverlayTexture.NO_OVERLAY, light, normal.x, normal.y, normal.z);
        }
    }

    public final PoseStack pose;
    private final SubmitNodeCollector collector;

    public Draw(PoseStack pose, SubmitNodeCollector collector) {
        this.pose = pose;
        this.collector = collector;
    }

    /** Solid pixels with holes, lit like an entity, both sides. */
    public void cutout(Identifier texture, Shape shape) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (p, buffer) -> shape.draw(new Quads(p, buffer)));
    }

    /** See-through and unshaded: its brightness is what the colours say, also under shader packs. Drawn after water. */
    public void glow(Identifier texture, Shape shape) {
        SubmitNodeCollector.CustomGeometryRenderer r = (p, buffer) -> shape.draw(new Quads(p, buffer));
        // the first kind keeps clouds behind it from painting over it; a shader pack would shade it, so there the glowing kind
        var type = Shaders.on() ? RenderTypes.entityTranslucentEmissive(texture) : RenderTypes.entityTranslucent(texture, false);
        if (collector instanceof SubmitNodeStorage storage) {
            storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.last().copy(), type, r));
        } else {
            collector.submitCustomGeometry(pose, type, r);
        }
    }
}
