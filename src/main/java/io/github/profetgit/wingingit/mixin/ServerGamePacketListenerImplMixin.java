package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlideServer;
//? if >=26.1 {
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ServerboundPickItemPacket;
*///?}
//? if <1.21 {
/*import io.github.profetgit.wingingit.old.KnownMovement;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Unique;
*///?}
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A glider that climbs is not a cheat: the "floating too long" count stays at zero while the server says it glides. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin
//? if <1.21 {
    /*implements KnownMovement
*///?}
{
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private int aboveGroundTickCount;

    //? if >=26.1 {
    @Inject(method = "tickPlayer", at = @At("HEAD"))
    private void wingingit$floating(CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*@Inject(method = "tick", at = @At("HEAD"))
    private void wingingit$floating(CallbackInfo ci) {
    *///?}
        if (!Glide.of(player).open()) return;
        clientIsFloating = false;
        aboveGroundTickCount = 0;
    }

    /** Both hands are on the bar: no stabbing; swapping hands or dropping lets go. */
    @Inject(method = "handlePlayerAction", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void wingingit$action(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (!Glide.of(player).open()) return;
        switch (packet.getAction()) {
            //? if >=26.1 {
            case STAB -> ci.cancel();
            //?}
            case SWAP_ITEM_WITH_OFFHAND, DROP_ITEM, DROP_ALL_ITEMS -> GlideServer.close(player, true);
            default -> {}
        }
    }

    //? if >=26.1 {
    @Inject(method = "handlePickItemFromBlock", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void wingingit$pickBlock(ServerboundPickItemFromBlockPacket packet, CallbackInfo ci) {
        if (Glide.of(player).open()) ci.cancel();
    }

    @Inject(method = "handlePickItemFromEntity", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void wingingit$pickEntity(ServerboundPickItemFromEntityPacket packet, CallbackInfo ci) {
        if (Glide.of(player).open()) ci.cancel();
    }
    //?} else {
    /*@Inject(method = "handlePickItem", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void wingingit$pick(ServerboundPickItemPacket packet, CallbackInfo ci) {
        if (Glide.of(player).open()) ci.cancel();
    }
    *///?}
    //? if <1.21 {
    /*@Unique
    private Vec3 wingingit$from, wingingit$moved = Vec3.ZERO;
    @Unique
    private int wingingit$heard;

    // like the newer games: a client that goes quiet is standing still, not holding its last speed
    @Override
    public Vec3 wingingit$known() {
        return player.tickCount - wingingit$heard > 1 ? Vec3.ZERO : wingingit$moved;
    }

    // not at HEAD: that also runs on the network thread, before the packet is queued for the game thread
    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void wingingit$movingFrom(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        wingingit$from = player.position();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void wingingit$movedBy(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (wingingit$from == null) return;
        wingingit$moved = player.position().subtract(wingingit$from);
        wingingit$heard = player.tickCount;
    }
    *///?}
}
