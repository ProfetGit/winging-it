package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^* The drop key would throw away the wing you hang from. ^/
@Mixin(LocalPlayer.class)
public abstract class BusyDropMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void wingingit$holdOn(boolean all, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (Glide.of(player).open() && player.getInventory().getSelected().is(WingingIt.GLIDER)) cir.setReturnValue(false);
    }
}
*///?}
