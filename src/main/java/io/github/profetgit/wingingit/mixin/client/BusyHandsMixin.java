package io.github.profetgit.wingingit.mixin.client;

import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holding the attack button mines nothing and the pick button does nothing while the glider is open. */
@Mixin(Minecraft.class)
public abstract class BusyHandsMixin {
    @Shadow public @Nullable LocalPlayer player;
    @Shadow public @Nullable MultiPlayerGameMode gameMode;

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void wingingit$mine(boolean down, CallbackInfo ci) {
        if (player == null || gameMode == null || !Glide.of(player).open()) return;
        gameMode.stopDestroyBlock();
        ci.cancel();
    }

    //? if >=26.1 {
    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    *///?}
    private void wingingit$pick(CallbackInfo ci) {
        if (player != null && Glide.of(player).open()) ci.cancel();
    }
}
