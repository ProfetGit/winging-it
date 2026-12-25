package io.github.profetgit.wingingit.mixin.old;

// only the versions before 26 have these classes
//? if <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.client.FirstPerson;
import io.github.profetgit.wingingit.old.client.HandRenderer;
import io.github.profetgit.wingingit.old.client.SubmitNodeCollector;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* Runs before Punchy (priority 1000), which draws its own hands from the same spot. ^/
@Mixin(value = ItemInHandRenderer.class, priority = 500)
public abstract class ItemInHandRendererMixin {
    @Unique
    private float wingingit$carried;

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void wingingit$bar(float partial, PoseStack ps, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, CallbackInfo ci) {
        if (FirstPerson.submit(ps, new SubmitNodeCollector(buffers), HandRenderer.state(player, light), partial)) {
            // the game draws its buffers at the end of the method left out here
            buffers.endBatch();
            ci.cancel();
            return;
        }
        wingingit$carried = FirstPerson.carry(partial);
        if (wingingit$carried > 0) ps.translate(0, wingingit$carried, 0);
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void wingingit$back(float partial, PoseStack ps, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light, CallbackInfo ci) {
        if (wingingit$carried > 0) ps.translate(0, -wingingit$carried, 0);
        wingingit$carried = 0;
    }
}
*///?}
