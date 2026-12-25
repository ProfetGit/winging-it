package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.minecraft.client.Minecraft;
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

/^* The bundle in the hand is the wing overhead now. ^/
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void wingingit$overhead(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack ps,
                                    MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof Player p && stack.is(WingingIt.GLIDER) && GlidePose.of(p).shown() && wingingit$shown(p).cloth() > 0) ci.cancel();
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", shift = At.Shift.AFTER))
    private void wingingit$across(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack ps,
                                  MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof Player p && stack.is(WingingIt.GLIDER) && GlidePose.of(p).shown()) GliderLayer.across(ps, wingingit$shown(p), arm);
    }

    private static GlidePose.Shown wingingit$shown(Player p) {
        return GlidePose.of(p).at(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
*///?}
