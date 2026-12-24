package io.github.profetgit.wingingit.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.wingingit.item.GliderItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A glider never breaks: whatever wears it, the last point stays. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
    private int wingingit$neverBreaks(int amount) {
        ItemStack self = (ItemStack) (Object) this;
        if (amount <= 0 || !(self.getItem() instanceof GliderItem)) return amount;
        return Math.min(amount, Math.max(0, self.getMaxDamage() - 1 - self.getDamageValue()));
    }
}
