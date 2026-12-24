package io.github.profetgit.wingingit.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The glider: a rolled bundle in the hand, an open wing overhead in the air. */
public final class GliderItem extends Item {
    /** Undyed wool. */
    public static final int CREAM = 0xFFE9DCC3;

    public GliderItem(Properties properties) {
        super(properties);
    }

    /** The cloth's colour, opaque ARGB. */
    public static int color(ItemStack stack) {
        return CREAM;
    }

    /** Worn out: it can't be opened until it is mended with wool. */
    public static boolean torn(ItemStack stack) {
        return false;
    }
}
