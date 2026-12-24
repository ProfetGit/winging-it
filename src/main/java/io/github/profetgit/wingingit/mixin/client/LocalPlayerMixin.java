package io.github.profetgit.wingingit.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.wingingit.client.LocalGlide;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla asks this on every fresh jump press in the air: the glider in the hand goes before the elytra on the back. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;tryToStartFallFlying()Z"))
    private boolean wingingit$open(LocalPlayer self, Operation<Boolean> original) {
        return !LocalGlide.tryOpen(self) && original.call(self);
    }
}
