package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* What the newest game's render state is told, said to the player for the length of one drawing. ^/
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Unique
    private float[] wingingit$turned;

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void wingingit$face(AbstractClientPlayer p, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        wingingit$turned = null;
        if (!GlidePose.of(p).shown()) return;
        // the chest faces the way it flies, not the way the head turns
        GlidePose.Shown s = GlidePose.of(p).at(partial);
        float head = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
        float body = Mth.rotLerp(s.up(), Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), s.course());
        head = body + Mth.clamp(Mth.wrapDegrees(head - body), -75, 75);
        wingingit$turned = new float[] {p.yBodyRotO, p.yBodyRot, p.yHeadRotO, p.yHeadRot};
        p.yBodyRotO = p.yBodyRot = body;
        p.yHeadRotO = p.yHeadRot = head;
    }

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void wingingit$faceBack(AbstractClientPlayer p, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (wingingit$turned == null) return;
        p.yBodyRotO = wingingit$turned[0];
        p.yBodyRot = wingingit$turned[1];
        p.yHeadRotO = wingingit$turned[2];
        p.yHeadRot = wingingit$turned[3];
    }

    //? if >=1.21 {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("RETURN"))
    private void wingingit$tilt(AbstractClientPlayer p, PoseStack ps, float bob, float bodyRot, float partial, float scale, CallbackInfo ci) {
    //?} else {
    /^@Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V", at = @At("RETURN"))
    private void wingingit$tilt(AbstractClientPlayer p, PoseStack ps, float bob, float bodyRot, float partial, CallbackInfo ci) {
    ^///?}
        if (GlidePose.of(p).shown()) GliderLayer.tilt(ps, GlidePose.of(p).at(partial), 1);
    }

    /^* The name floats over the wing, not in it. ^/
    //? if >=1.21 {
    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V", at = @At("HEAD"))
    private void wingingit$nameUp(AbstractClientPlayer p, Component name, PoseStack ps, MultiBufferSource buffers, int light, float partial, CallbackInfo ci) {
        ps.pushPose();
        if (GlidePose.of(p).shown()) ps.translate(0, 0.95f * GlidePose.of(p).at(partial).up(), 0);
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V", at = @At("RETURN"))
    private void wingingit$nameBack(AbstractClientPlayer p, Component name, PoseStack ps, MultiBufferSource buffers, int light, float partial, CallbackInfo ci) {
        ps.popPose();
    }
    //?} else {
    /^@Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void wingingit$nameUp(AbstractClientPlayer p, Component name, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        ps.pushPose();
        if (GlidePose.of(p).shown()) ps.translate(0, 0.95f * GlidePose.of(p).at(1).up(), 0);
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("RETURN"))
    private void wingingit$nameBack(AbstractClientPlayer p, Component name, PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        ps.popPose();
    }
    ^///?}
}
*///?}
