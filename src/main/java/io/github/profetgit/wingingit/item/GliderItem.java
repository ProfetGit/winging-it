package io.github.profetgit.wingingit.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
//? if >=1.20.5 {
import net.minecraft.world.item.component.DyedItemColor;
//?}
//? if >=26.1 {
import net.minecraft.world.item.component.TooltipDisplay;
//?}

/** The glider: a rolled bundle in the hand, an open wing overhead in the air. */
public final class GliderItem extends Item
//? if <1.20.5 {
    /*implements net.minecraft.world.item.DyeableLeatherItem
*///?}
{
    /** Undyed wool. */
    public static final int CREAM = 0xFFF2E2C0;
    public static final int DURABILITY = 480;

    public GliderItem(Properties properties) {
        super(properties);
    }

    /** The cloth's colour, opaque ARGB. */
    public static int color(ItemStack stack) {
        //? if >=1.20.5 {
        return DyedItemColor.getOrDefault(stack, CREAM);
        //?} else {
        /*var shown = stack.getTagElement("display");
        return shown != null && shown.contains("color", 99) ? 0xFF000000 | shown.getInt("color") : CREAM;
        *///?}
    }
    //? if <1.20.5 {
    /*@Override
    public int getColor(ItemStack stack) {
        return color(stack) & 0xFFFFFF;
    }
    *///?}
    //? if <26.1 {
    /*@Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack with) {
        return with.is(net.minecraft.tags.ItemTags.WOOL);
    }

    @Override
    public int getEnchantmentValue() {
        return 1;
    }
    *///?}

    /** Worn out: it can't be opened until it is mended with wool. Wear stops one point short of breaking. */
    public static boolean torn(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage() - 1;
    }

    //? if >=26.1 {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        if (torn(stack)) out.accept(Component.translatable("tooltip.wingingit.torn").withStyle(ChatFormatting.GRAY));
    }
    //?} else if >=1.21 {
    /*@Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> out, TooltipFlag flag) {
        if (torn(stack)) out.add(Component.translatable("tooltip.wingingit.torn").withStyle(ChatFormatting.GRAY));
    }
    *///?} else {
    /*@Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<Component> out, TooltipFlag flag) {
        if (torn(stack)) out.add(Component.translatable("tooltip.wingingit.torn").withStyle(ChatFormatting.GRAY));
    }
    *///?}
}
