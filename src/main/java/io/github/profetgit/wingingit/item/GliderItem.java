package io.github.profetgit.wingingit.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.TooltipDisplay;

/** The glider: a rolled bundle in the hand, an open wing overhead in the air. */
public final class GliderItem extends Item {
    /** Undyed wool. */
    public static final int CREAM = 0xFFF2E2C0;
    public static final int DURABILITY = 480;

    public GliderItem(Properties properties) {
        super(properties);
    }

    /** The cloth's colour, opaque ARGB. */
    public static int color(ItemStack stack) {
        return DyedItemColor.getOrDefault(stack, CREAM);
    }

    /** Worn out: it can't be opened until it is mended with wool. Wear stops one point short of breaking. */
    public static boolean torn(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        if (torn(stack)) out.accept(Component.translatable("tooltip.wingingit.torn").withStyle(ChatFormatting.GRAY));
    }
}
