package io.github.profetgit.wingingit.mixin.port;

import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge and Forge: the wing on the player, after the game's own layers. */
@Mixin(AvatarRenderer.class)
public abstract class PlayerLayerMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void wingingit$layers(CallbackInfo ci) {
        FabricClient.layers((LivingEntityRenderer<?, ?/*? if >=26.1 {*/, ?/*?}*/>) (Object) this, ((AddLayer) this)::wingingit$add);
    }
}
