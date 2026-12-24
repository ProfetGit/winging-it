package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** A glider that climbs is not a cheat: the "floating too long" count stays at zero while the server says it glides. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private int aboveGroundTickCount;

    @Inject(method = "tickPlayer", at = @At("HEAD"))
    private void wingingit$floating(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (!Glide.of(player).open()) return;
        clientIsFloating = false;
        aboveGroundTickCount = 0;
    }
}
