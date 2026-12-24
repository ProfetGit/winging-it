package io.github.profetgit.wingingit.mixin.client;

import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.LocalGlide;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerClientMixin implements GlidePose.Holder {
    @Unique
    private GlidePose wingingit$pose;

    @Override
    public GlidePose wingingit$pose() {
        if (wingingit$pose == null) wingingit$pose = new GlidePose();
        return wingingit$pose;
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void wingingit$fly(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer p && LocalGlide.travel(p)) ci.cancel();
    }
}
