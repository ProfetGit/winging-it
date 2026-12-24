package io.github.profetgit.wingingit.mixin;

import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Player.class)
public abstract class PlayerMixin implements Glide.Holder {
    @Unique
    private Glide wingingit$glide;

    @Override
    public Glide wingingit$glide() {
        if (wingingit$glide == null) wingingit$glide = new Glide();
        return wingingit$glide;
    }
}
