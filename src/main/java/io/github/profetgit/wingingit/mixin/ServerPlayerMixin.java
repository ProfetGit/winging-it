package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.GlideServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Being moved elsewhere folds the glider. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("HEAD"))
    private void wingingit$teleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
        GlideServer.close((ServerPlayer) (Object) this, true);
    }

    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
    private void wingingit$teleportTo(double x, double y, double z, CallbackInfo ci) {
        GlideServer.close((ServerPlayer) (Object) this, true);
    }
}
