package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * ParCool cancels the turning of a player's body while it moves them, our lean with it, and Punchy Moves sways what was
 * turned. With either installed, a glider's body is turned again once they are done.
 ^/
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow
    protected abstract void scale(LivingEntity e, PoseStack ps, float partial);

    @Unique
    private static final boolean wingingit$MOVERS = FabricLoader.getInstance().isModLoaded("parcool")
            || FabricLoader.getInstance().isModLoaded("punchy_moves");
    @Unique
    private final Matrix4f wingingit$pose = new Matrix4f();
    @Unique
    private final Matrix3f wingingit$normal = new Matrix3f();

    //? if >=1.21 {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"))
    //?} else {
    /^@Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"))
    ^///?}
    private void wingingit$unturned(LivingEntity e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!wingingit$MOVERS) return;
        wingingit$pose.set(ps.last().pose());
        wingingit$normal.set(ps.last().normal());
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private void wingingit$turnAgain(LivingEntity e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!wingingit$MOVERS || !(e instanceof AbstractClientPlayer p) || !GlidePose.of(p).shown()) return;
        if (p.deathTime > 0 || LivingEntityRenderer.isEntityUpsideDown(p)) return;
        GlidePose.Shown s = GlidePose.of(p).at(partial);
        PoseStack ours = new PoseStack();
        ours.last().pose().set(wingingit$pose);
        ours.last().normal().set(wingingit$normal);
        ours.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)));
        GliderLayer.tilt(ours, s, 1);
        ours.scale(-1, -1, 1);
        scale(e, ours, partial);
        ours.translate(0, -1.501f, 0);
        ps.last().pose().lerp(ours.last().pose(), s.up());
        ps.last().normal().lerp(ours.last().normal(), s.up());
    }
}
*///?}
