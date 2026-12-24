package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlideServer;
//? if >=26.1 {
import net.minecraft.server.level.ServerLevel;
//?}
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin implements Glide.Holder {
    @Unique
    private Glide wingingit$glide;

    @Override
    public Glide wingingit$glide() {
        if (wingingit$glide == null) wingingit$glide = new Glide((Player) (Object) this);
        return wingingit$glide;
    }

    @Unique
    private float wingingit$health;

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    //? if >=26.1 {
    private void wingingit$before(ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
    //?} else {
    /*private void wingingit$before(DamageSource source, float damage, CallbackInfo ci) {
    *///?}
        Player self = (Player) (Object) this;
        wingingit$health = self.getHealth() + self.getAbsorptionAmount();
    }

    /** What got through armour and everything else, hearts of absorption included. */
    @Inject(method = "actuallyHurt", at = @At("RETURN"))
    //? if >=26.1 {
    private void wingingit$after(ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
    //?} else {
    /*private void wingingit$after(DamageSource source, float damage, CallbackInfo ci) {
    *///?}
        if ((Object) this instanceof ServerPlayer p) GlideServer.hurt(p, wingingit$health - p.getHealth() - p.getAbsorptionAmount());
    }
}
