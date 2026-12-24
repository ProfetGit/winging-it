package io.github.profetgit.wingingit.mixin.client;

// before 26 the classes in mixin/old take its place
//? if >=26.1 {
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Body and armour share this model, so both take the pose. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void wingingit$pose(AvatarRenderState state, CallbackInfo ci) {
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        if (s != null) GliderLayer.pose((PlayerModel) (Object) this, s);
    }
}
//?}
