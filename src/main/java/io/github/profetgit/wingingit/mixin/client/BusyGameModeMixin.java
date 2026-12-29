package io.github.profetgit.wingingit.mixin.client;

// before 26 the classes in mixin/old take its place
//? if >=26.3 {
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The drop key would throw away the wing you hang from. */
@Mixin(MultiPlayerGameMode.class)
public abstract class BusyGameModeMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void wingingit$holdOn(LocalPlayer player, boolean all, CallbackInfo ci) {
        if (Glide.of(player).open() && player.getInventory().getSelectedItem().is(WingingIt.GLIDER)) ci.cancel();
    }
}
//?} else if >=26.1 {
/*import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The drop key would throw away the wing you hang from.
@Mixin(LocalPlayer.class)
public abstract class BusyGameModeMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void wingingit$holdOn(boolean all, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (Glide.of(player).open() && player.getInventory().getSelectedItem().is(WingingIt.GLIDER)) cir.setReturnValue(false);
    }
}
*///?}
