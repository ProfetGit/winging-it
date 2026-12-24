package io.github.profetgit.wingingit.mixin.old;

import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import io.github.profetgit.wingingit.old.client.HandRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body and armour share this model, so both take the pose. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void wingingit$pose(LivingEntity entity, float limbPos, float limbSpeed, float age, float yRot, float xRot, CallbackInfo ci) {
        if (HandRenderer.drawing || !(entity instanceof AbstractClientPlayer p) || !GlidePose.of(p).shown()) return;
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        GliderLayer.pose(m, GlidePose.of(p).at(Math.min(1, Math.max(0, age - p.tickCount))));
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }
}
