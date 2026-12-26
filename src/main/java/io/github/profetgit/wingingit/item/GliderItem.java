package io.github.profetgit.wingingit.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** The glider: a rolled bundle in the hand, an open wing overhead in the air. */
public final class GliderItem extends Item {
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
        DyeColor base = stack.get(DataComponents.BASE_COLOR);
        if (base == null) return List.of();
        List<Paint> out = new ArrayList<>();
        out.add(new Paint(null, base.getTextureDiffuseColor()));
        for (BannerPatternLayers.Layer layer : stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers()) {
            Identifier asset = layer.pattern().value().assetId();
            out.add(new Paint(Identifier.fromNamespaceAndPath(asset.getNamespace(), "textures/entity/banner/" + asset.getPath() + ".png"),
                layer.color().getTextureDiffuseColor()));
        }
        return List.copyOf(out);
    }

    /** The cloth's colour, opaque ARGB. */
    public static int color(ItemStack stack) {
        DyeColor base = stack.get(DataComponents.BASE_COLOR);
        if (base != null) return base.getTextureDiffuseColor();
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
