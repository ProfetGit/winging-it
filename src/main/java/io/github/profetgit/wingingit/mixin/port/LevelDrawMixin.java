package io.github.profetgit.wingingit.mixin.port;

import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.1 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
//?} else if <1.21 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
*///?}

/** NeoForge and Forge: the moment Fabric gives a mod to draw in the world. */
@Mixin(LevelRenderer.class)
public abstract class LevelDrawMixin {
    //? if >=26.1 {
    @Inject(method = "submitFeatures", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/renderer/LevelRenderer;submitBlockEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/state/level/LevelRenderState;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
    private void wingingit$draw(LevelRenderState state, SubmitNodeCollector to, boolean outline, CallbackInfo ci) {
        FabricClient.submit(to);
    }
    //?} else if >=1.21 {
    /*@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudsType()Lnet/minecraft/client/CloudStatus;"))
    private void wingingit$draw(CallbackInfo ci) {
        FabricClient.draw(new com.mojang.blaze3d.vertex.PoseStack());
    }
    *///?} else {
    /*@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;getCloudsType()Lnet/minecraft/client/CloudStatus;"))
    private void wingingit$draw(PoseStack ps, float partial, long limit, boolean outline, Camera camera, GameRenderer game, LightTexture light, Matrix4f projection, CallbackInfo ci) {
        FabricClient.draw(ps);
    }
    *///?}
}
