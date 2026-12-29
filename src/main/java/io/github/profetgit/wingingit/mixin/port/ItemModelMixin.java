package io.github.profetgit.wingingit.mixin.port;

//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// NeoForge and Forge: the glider's item is drawn by the mod
@Mixin(BlockEntityWithoutLevelRenderer.class)
public abstract class ItemModelMixin {
    @Inject(method = "renderByItem", at = @At("HEAD"), cancellable = true)
    private void wingingit$glider(ItemStack stack, ItemDisplayContext mode, PoseStack ps, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        if (FabricClient.item(stack, mode, ps, buffers, light, overlay)) ci.cancel();
    }
}
*///?}
