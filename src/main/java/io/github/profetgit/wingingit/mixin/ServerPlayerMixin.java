package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.GlideServer;
import net.minecraft.server.level.ServerPlayer;
//? if >=26.1 {
import net.minecraft.world.level.portal.TeleportTransition;
//?} else if >=1.21 {
/*import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.portal.DimensionTransition;
*///?} else {
/*import net.minecraft.server.level.ServerLevel;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Being moved elsewhere folds the glider and ends the flight. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    //? if >=26.1 {
    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("HEAD"))
    private void wingingit$teleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }
    //?} else if >=1.21 {
    /*@Inject(method = "changeDimension", at = @At("HEAD"))
    private void wingingit$teleport(DimensionTransition transition, CallbackInfoReturnable<net.minecraft.world.entity.Entity> cir) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V", at = @At("HEAD"))
    private void wingingit$teleportWorld(ServerLevel level, double x, double y, double z, float yRot, float xRot, CallbackInfo ci) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z", at = @At("HEAD"))
    private void wingingit$teleportCommand(ServerLevel level, double x, double y, double z, java.util.Set<net.minecraft.world.entity.RelativeMovement> relative,
                                           float yRot, float xRot, CallbackInfoReturnable<Boolean> cir) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }
    *///?} else {
    /*@Inject(method = "changeDimension", at = @At("HEAD"))
    private void wingingit$teleport(ServerLevel level, CallbackInfoReturnable<net.minecraft.world.entity.Entity> cir) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }

    @Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V", at = @At("HEAD"))
    private void wingingit$teleportWorld(ServerLevel level, double x, double y, double z, float yRot, float xRot, CallbackInfo ci) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }
    *///?}

    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
    private void wingingit$teleportTo(double x, double y, double z, CallbackInfo ci) {
        GlideServer.moved((ServerPlayer) (Object) this);
    }
}
