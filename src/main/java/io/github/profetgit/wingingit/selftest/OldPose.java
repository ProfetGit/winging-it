package io.github.profetgit.wingingit.selftest;

// only the versions before 26 draw like this
//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/^* A last layer on your own player: sees every drawing as it is really made, other mods' work included. ^/
final class OldPose extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static float armsOff, bodyOff, tiltOff, asked;
    static int frames;
    private static OldPose probe;
    private static List<Object> layers;

    private OldPose(PlayerRenderer renderer) {
        super(renderer);
    }

    @SuppressWarnings("unchecked")
    static void watch(Minecraft mc) {
        armsOff = bodyOff = tiltOff = asked = 0;
        frames = 0;
        PlayerRenderer renderer = (PlayerRenderer) (Object) mc.getEntityRenderDispatcher().getRenderer(mc.player);
        try {
            for (Field field : LivingEntityRenderer.class.getDeclaredFields())
                if (field.getType() == List.class) {
                    field.setAccessible(true);
                    layers = (List<Object>) field.get(renderer);
                }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        layers.add(probe = new OldPose(renderer));
    }

    static void stop(Minecraft mc) {
        layers.remove(probe);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbPos, float limbSpeed, float partial,
                       float age, float yRot, float xRot) {
        if (p != Minecraft.getInstance().player || !GlidePose.of(p).shown()) return;
        GlidePose.Shown s = GlidePose.of(p).at(partial);
        frames++;
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        ModelPart[] parts = {m.rightArm, m.leftArm, m.body, m.rightLeg, m.leftLeg, m.head};
        float[] drawn = angles(parts);
        GliderLayer.pose(m, s, xRot, Mth.clamp(Mth.wrapDegrees(yRot), -75, 75));
        float[] ours = angles(parts);
        for (int i = 0; i < parts.length; i++) {
            parts[i].xRot = drawn[i * 3];
            parts[i].yRot = drawn[i * 3 + 1];
            parts[i].zRot = drawn[i * 3 + 2];
        }
        for (int i = 0; i < 15; i++) {
            float off = Math.abs(Mth.wrapDegrees((drawn[i] - ours[i]) * Mth.RAD_TO_DEG));
            if (i < 6) armsOff = Math.max(armsOff, off);
            else bodyOff = Math.max(bodyOff, off);
        }
        PoseStack want = new PoseStack();
        //? if <1.21 {
        /^Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        want.mulPose(Axis.XP.rotationDegrees(camera.getXRot()));
        want.mulPose(Axis.YP.rotationDegrees(camera.getYRot() + 180));
        ^///?}
        want.mulPose(Axis.YP.rotationDegrees(180 - s.course()));
        Quaternionf upright = turn(want);
        GliderLayer.tilt(want, s, 1);
        asked = Math.max(asked, apart(upright, turn(want)));
        want.scale(-1, -1, 1);
        tiltOff = Math.max(tiltOff, apart(turn(ps), turn(want)));
    }

    private static float[] angles(ModelPart[] parts) {
        float[] a = new float[parts.length * 3];
        for (int i = 0; i < parts.length; i++) {
            a[i * 3] = parts[i].xRot;
            a[i * 3 + 1] = parts[i].yRot;
            a[i * 3 + 2] = parts[i].zRot;
        }
        return a;
    }

    private static Quaternionf turn(PoseStack ps) {
        return ps.last().pose().getUnnormalizedRotation(new Quaternionf());
    }

    private static float apart(Quaternionf a, Quaternionf b) {
        return 2 * (float) Math.acos(Math.min(1, Math.abs(a.dot(b)))) * Mth.RAD_TO_DEG;
    }
}
*///?}
