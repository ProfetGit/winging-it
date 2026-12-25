package io.github.profetgit.wingingit.mixin.client;

// before 26 the classes in mixin/old take its place
//? if >=26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before mods that read the walk from the state (priority). */
@Mixin(value = AvatarRenderer.class, priority = 900)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void wingingit$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        boolean shown = entity instanceof Player p && GlidePose.of(p).shown();
        state.setData(GlidePose.KEY, shown ? GlidePose.of((Player) entity).at(partial) : null);
        if (!shown) return;
        // the chest faces the way it flies, not the way the head turns
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        float head = state.yRot + state.bodyRot;
        state.bodyRot = Mth.rotLerp(s.up(), state.bodyRot, s.course());
        state.yRot = Mth.clamp(Mth.wrapDegrees(head - state.bodyRot), -75, 75);
        // nobody runs in the air: packs and other mods make their run from this
        state.walkAnimationSpeed *= 1 - s.arms();
        // the name floats over the wing, not in it
        if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.add(0, 0.95 * s.up(), 0);
        if (s.cloth() <= 0) return;
        // the bundle in the hand is the wing overhead now
        if (state.rightHandItemStack.is(WingingIt.GLIDER)) state.rightHandItemState.clear();
        if (state.leftHandItemStack.is(WingingIt.GLIDER)) state.leftHandItemState.clear();
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
    private void wingingit$tilt(AvatarRenderState state, PoseStack ps, float bodyRot, float scale, CallbackInfo ci) {
        GlidePose.Shown s = state.getData(GlidePose.KEY);
        if (s != null) GliderLayer.tilt(ps, s, 1);
    }
}
//?}
