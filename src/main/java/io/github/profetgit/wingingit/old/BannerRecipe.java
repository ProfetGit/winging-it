package io.github.profetgit.wingingit.old;

//? if <26.1 {
/*import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

// A glider and a banner: the design goes onto the cloth. The newest game has this recipe built in.
public final class BannerRecipe extends CustomRecipe {
    public static final RecipeSerializer<BannerRecipe> SERIALIZER = new SimpleCraftingRecipeSerializer<>(BannerRecipe::new);

    //? if >=1.21 {
    public BannerRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(net.minecraft.world.item.crafting.CraftingInput in, Level level) {
        java.util.List<ItemStack> all = new java.util.ArrayList<>();
        for (int i = 0; i < in.size(); i++) if (!in.getItem(i).isEmpty()) all.add(in.getItem(i));
        return parts(all) != null;
    }

    @Override
    public ItemStack assemble(net.minecraft.world.item.crafting.CraftingInput in, net.minecraft.core.HolderLookup.Provider registries) {
        java.util.List<ItemStack> all = new java.util.ArrayList<>();
        for (int i = 0; i < in.size(); i++) if (!in.getItem(i).isEmpty()) all.add(in.getItem(i));
        ItemStack[] parts = parts(all);
        if (parts == null) return ItemStack.EMPTY;
        ItemStack out = parts[0].copy();
        out.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, parts[1].get(net.minecraft.core.component.DataComponents.BANNER_PATTERNS));
        out.set(net.minecraft.core.component.DataComponents.BASE_COLOR, ((BannerItem) parts[1].getItem()).getColor());
        return out;
    }
    //?} else {
    /^public BannerRecipe(net.minecraft.resources.ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(net.minecraft.world.inventory.CraftingContainer in, Level level) {
        return parts(filled(in)) != null;
    }

    @Override
    public ItemStack assemble(net.minecraft.world.inventory.CraftingContainer in, net.minecraft.core.RegistryAccess registries) {
        ItemStack[] parts = parts(filled(in));
        if (parts == null) return ItemStack.EMPTY;
        ItemStack out = parts[0].copy();
        var data = net.minecraft.world.item.BlockItem.getBlockEntityData(parts[1]);
        var copy = data == null ? new net.minecraft.nbt.CompoundTag() : data.copy();
        copy.putInt("Base", ((BannerItem) parts[1].getItem()).getColor().getId());
        net.minecraft.world.item.BlockItem.setBlockEntityData(out, net.minecraft.world.level.block.entity.BlockEntityType.BANNER, copy);
        return out;
    }

    private static java.util.List<ItemStack> filled(net.minecraft.world.inventory.CraftingContainer in) {
        java.util.List<ItemStack> all = new java.util.ArrayList<>();
        for (int i = 0; i < in.getContainerSize(); i++) if (!in.getItem(i).isEmpty()) all.add(in.getItem(i));
        return all;
    }
    ^///?}

    // The plain glider and the banner, or null if the grid holds anything else.
    private static ItemStack[] parts(java.util.List<ItemStack> all) {
        if (all.size() != 2) return null;
        boolean first = all.get(0).getItem() instanceof BannerItem;
        ItemStack banner = all.get(first ? 0 : 1), glider = all.get(first ? 1 : 0);
        if (!(banner.getItem() instanceof BannerItem) || !glider.is(WingingIt.GLIDER)) return null;
        return io.github.profetgit.wingingit.item.GliderItem.base(glider) == null ? new ItemStack[] {glider, banner} : null;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }
}
*///?}
