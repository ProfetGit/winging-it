package io.github.profetgit.wingingit.mixin.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.GlidePose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A dive widens the view a little; vanilla's own FOV Effects slider still rules it. */
@Mixin(AbstractClientPlayer.class)
public abstract class WiderViewMixin {
    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    //? if >=26.1 {
    private void wingingit$widen(boolean firstPerson, float effects, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof LocalPlayer p) || !GlidePose.of(p).shown()) return;
    //?} else {
    /*private void wingingit$widen(CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof LocalPlayer p) || !GlidePose.of(p).shown()) return;
        float effects = net.minecraft.client.Minecraft.getInstance().options.fovEffectScale().get().floatValue();
    *///?}
        float fast = GlidePose.of(p).at(1).fast();
        cir.setReturnValue(cir.getReturnValueF() * Mth.lerp(effects, 1, 1 + 0.08f * fast * (float) Config.get().view.widen));
    }
}
