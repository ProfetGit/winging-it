package io.github.profetgit.wingingit.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game's own "hands are busy" answer, as when rowing: a click neither attacks nor uses, and nothing swings. */
@Mixin(LocalPlayer.class)
public abstract class BusyPlayerMixin {
    @ModifyReturnValue(method = "isHandsBusy", at = @At("RETURN"))
    private boolean wingingit$onTheBar(boolean busy) {
        return busy || Glide.of((LocalPlayer) (Object) this).open();
    }
}
