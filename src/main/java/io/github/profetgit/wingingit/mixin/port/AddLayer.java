package io.github.profetgit.wingingit.mixin.port;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface AddLayer {
    @SuppressWarnings("rawtypes")
    @Invoker("addLayer")
    boolean wingingit$add(RenderLayer layer);
}
