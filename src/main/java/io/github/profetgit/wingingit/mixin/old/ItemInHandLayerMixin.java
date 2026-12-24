package io.github.profetgit.wingingit.mixin.old;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.GlidePose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The bundle in the hand is the wing overhead now. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void wingingit$overhead(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack ps,
                                    MultiBufferSource buffers, int light, CallbackInfo ci) {
        // the age of a player being drawn runs ahead of its ticks by a part of one: any part will do for this
        if (entity instanceof Player p && stack.is(WingingIt.GLIDER) && GlidePose.of(p).shown() && GlidePose.of(p).at(1).cloth() > 0) ci.cancel();
    }
}
