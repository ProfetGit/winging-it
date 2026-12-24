package io.github.profetgit.wingingit.old.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.item.GliderItem;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * What the newest game's item definition says, before there was one: a flat icon in the inventory, on the ground and in
 * frames (with its own frame for black wool), the rolled bundle in a hand or on a head, torn looks when worn out.
 */
public final class OldItem {
    /** Black dye on the cloth. */
    private static final int BLACK = 0x1D1D21;

    private OldItem() {}

    public static void register() {
        ResourceLocation[] models = Stream.of("glider_flat", "glider_torn", "glider_dark", "glider_torn_dark", "glider_bundle", "glider_bundle_torn")
            .map(OldItem::model).toArray(ResourceLocation[]::new);
        ModelLoadingPlugin.register(context -> context.addModels(models));
        BuiltinItemRendererRegistry.INSTANCE.register(WingingIt.GLIDER, OldItem::render);
        ColorProviderRegistry.ITEM.register((stack, tint) -> tint == 0 ? GliderItem.color(stack) : -1, WingingIt.GLIDER);
    }

    private static ResourceLocation model(String name) {
        return WingingIt.id("item/" + name);
    }

    private static void render(ItemStack stack, ItemDisplayContext mode, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        boolean torn = GliderItem.torn(stack);
        String name = torn ? "glider_bundle_torn" : "glider_bundle";
        if (mode == ItemDisplayContext.GUI || mode == ItemDisplayContext.GROUND || mode == ItemDisplayContext.FIXED) {
            boolean dark = (GliderItem.color(stack) & 0xFFFFFF) == BLACK;
            name = dark ? torn ? "glider_torn_dark" : "glider_dark" : torn ? "glider_torn" : "glider_flat";
        }
        boolean left = mode == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || mode == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        ps.pushPose();
        // the game has already moved to the model's corner; the inner model does that itself
        ps.translate(0.5f, 0.5f, 0.5f);
        mc.getItemRenderer().render(stack, mode, left, ps, buffers, light, overlay, mc.getModelManager().getModel(model(name)));
        ps.popPose();
    }
}
