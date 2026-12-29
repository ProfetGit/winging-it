package io.github.profetgit.wingingit.mixin;

//? if >=26.1 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
//?}
import io.github.profetgit.wingingit.item.GliderItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if <26.1 {
/*import org.spongepowered.asm.mixin.injection.ModifyVariable;
*///?}

/** A glider never breaks: whatever wears it, the last point stays. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    //? if >=26.1 {
    //? if forge {
    /*@ModifyReturnValue(method = "processDurabilityChange(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;ZLjava/util/function/Consumer;)I", at = @At("RETURN"))
    *///?} else {
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    //?}
    private int wingingit$neverBreaks(int amount) {
    //?} else if >=1.21 {
    /*@ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    private int wingingit$neverBreaks(int amount) {
    *///?} else {
    /*@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private int wingingit$neverBreaks(int amount) {
    *///?}
        ItemStack self = (ItemStack) (Object) this;
        if (amount <= 0 || !(self.getItem() instanceof GliderItem)) return amount;
        return Math.min(amount, Math.max(0, self.getMaxDamage() - 1 - self.getDamageValue()));
    }
}
