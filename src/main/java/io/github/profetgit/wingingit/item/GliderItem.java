package io.github.profetgit.wingingit.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
//?}
import net.minecraft.world.item.DyeColor;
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

    /** One layer of a banner design: the game's picture of the pattern (null: all over) and its colour. */
    public record Paint(Identifier texture, int rgb) {}

    /** The banner design sewn on the cloth, from the bottom layer up; empty without one. */
    public static List<Paint> design(ItemStack stack) {
        DyeColor base = base(stack);
        if (base == null) return List.of();
        List<Paint> out = new ArrayList<>();
        out.add(new Paint(null, rgb(base)));
        //? if >=1.20.5 {
        for (BannerPatternLayers.Layer layer : stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers()) {
            Identifier asset = layer.pattern().value().assetId();
            out.add(layer(asset, layer.color()));
        }
        //?} else {
        /*var data = net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        var layers = net.minecraft.world.level.block.entity.BannerBlockEntity.createPatterns(base, data.getList("Patterns", 10));
        for (var layer : layers.subList(1, layers.size())) out.add(layer(layer.getFirst().unwrapKey().orElseThrow().location(), layer.getSecond()));
        *///?}
        return List.copyOf(out);
    }

    private static Paint layer(Identifier asset, DyeColor color) {
        return new Paint(Identifier.fromNamespaceAndPath(asset.getNamespace(), "textures/entity/banner/" + asset.getPath() + ".png"), rgb(color));
    }

    /** The colour of the banner sewn on, or null without one. */
    public static DyeColor base(ItemStack stack) {
        //? if >=1.20.5 {
        return stack.get(DataComponents.BASE_COLOR);
        //?} else {
        /*var data = net.minecraft.world.item.BlockItem.getBlockEntityData(stack);
        return data != null && data.contains("Base") ? DyeColor.byId(data.getInt("Base")) : null;
        *///?}
    }

    private static int rgb(DyeColor color) {
        //? if >=1.21 {
        return color.getTextureDiffuseColor();
        //?} else {
        /*float[] c = color.getTextureDiffuseColors();
        return 0xFF000000 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
        *///?}
    }

    /** The cloth's colour, opaque ARGB. */
    public static int color(ItemStack stack) {
        DyeColor base = base(stack);
        if (base != null) return rgb(base);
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
