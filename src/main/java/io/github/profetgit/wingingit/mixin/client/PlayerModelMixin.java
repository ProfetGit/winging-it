package io.github.profetgit.wingingit.mixin.client;

// before 26 the classes in mixin/old take its place
//? if >=26.1 {
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import io.github.profetgit.wingingit.compat.Emf;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body and armour share this model, so both take the pose. After other mods that pose the player (priority). */
@Mixin(value = PlayerModel.class, priority = 1500)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void wingingit$pose(AvatarRenderState state, CallbackInfo ci) {
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        PlayerModel model = (PlayerModel) (Object) this;
        if (s == null) {
            Emf.clear(model.root());
            return;
        }
        float down = state.xRot, side = state.yRot;
        Emf.pose(model.root(), () -> GliderLayer.pose(model, s, down, side));
    }
}
//?}
