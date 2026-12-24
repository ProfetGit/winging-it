package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlideServer;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromEntityPacket;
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
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private int aboveGroundTickCount;

    @Inject(method = "tickPlayer", at = @At("HEAD"))
    private void wingingit$floating(CallbackInfoReturnable<Boolean> cir) {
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
            case STAB -> ci.cancel();
            case SWAP_ITEM_WITH_OFFHAND, DROP_ITEM, DROP_ALL_ITEMS -> GlideServer.close(player, true);
            default -> {}
        }
    }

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
}
