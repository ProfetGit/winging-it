package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import io.github.profetgit.wingingit.compat.Emf;
import io.github.profetgit.wingingit.old.client.HandRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Body and armour share this model, so both take the pose. After other mods that pose the player (priority).
 * The model forgets the part it was baked from; Entity Model Features moves it by that part, so it is kept.
 ^/
@Mixin(value = PlayerModel.class, priority = 1500)
public abstract class PlayerModelMixin {
    @Unique
    private ModelPart wingingit$root;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void wingingit$keep(ModelPart root, boolean slim, CallbackInfo ci) {
        wingingit$root = root;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void wingingit$pose(LivingEntity entity, float limbPos, float limbSpeed, float age, float yRot, float xRot, CallbackInfo ci) {
        if (HandRenderer.drawing || !(entity instanceof AbstractClientPlayer p) || !GlidePose.of(p).shown()) {
            Emf.clear(wingingit$root);
            return;
        }
        PlayerModel<?> m = (PlayerModel<?>) (Object) this;
        GlidePose.Shown s = GlidePose.of(p).at(Math.min(1, Math.max(0, age - p.tickCount)));
        float side = Mth.clamp(Mth.wrapDegrees(yRot), -75, 75);
        Emf.pose(wingingit$root, () -> {
            GliderLayer.pose(m, s, xRot, side);
            m.hat.copyFrom(m.head);
            m.jacket.copyFrom(m.body);
            m.rightSleeve.copyFrom(m.rightArm);
            m.leftSleeve.copyFrom(m.leftArm);
            m.rightPants.copyFrom(m.rightLeg);
            m.leftPants.copyFrom(m.leftLeg);
        });
    }
}
*///?}
