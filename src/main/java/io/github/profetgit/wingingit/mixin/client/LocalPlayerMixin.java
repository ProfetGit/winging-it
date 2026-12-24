package io.github.profetgit.wingingit.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.wingingit.client.LocalGlide;
import net.minecraft.client.player.LocalPlayer;
//? if <26.1 {
/*import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla asks this on every fresh jump press in the air: the glider in the hand goes before the elytra on the back. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    //? if >=26.1 {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;tryToStartFallFlying()Z"))
    private boolean wingingit$open(LocalPlayer self, Operation<Boolean> original) {
        return !LocalGlide.tryOpen(self) && original.call(self);
    }
    //?} else {
    /*@org.spongepowered.asm.mixin.Unique
    private boolean wingingit$held;

    // the input still holds last tick's keys here
    @org.spongepowered.asm.mixin.injection.Inject(method = "aiStep", at = @At("HEAD"))
    private void wingingit$before(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        wingingit$held = ((LocalPlayer) (Object) this).input.jumping;
    }

    // before 26 the game only asks with an elytra on, so the glider answers when it looks for one
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack wingingit$open(LocalPlayer self, EquipmentSlot slot, Operation<ItemStack> original) {
        // that block also runs for a jump key held down
        boolean fresh = slot == EquipmentSlot.CHEST && !wingingit$held;
        return fresh && LocalGlide.tryOpen(self) ? ItemStack.EMPTY : original.call(self, slot);
    }
    *///?}
}
