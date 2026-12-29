package io.github.profetgit.wingingit.mixin.client;

// before 26 the classes in mixin/old take its place
//? if >=26.3 {
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.client.FirstPerson;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs before Punchy (priority 1000), which draws its own hands from the same spot. */
@Mixin(value = FirstPersonHandsAndItemsRenderer.class, priority = 500)
public abstract class FirstPersonHandsMixin {
    @Unique
    private float wingingit$carried;

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void wingingit$bar(float partial, PoseStack ps, SubmitNodeCollector collector, PlayerRenderState player,
                               FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        if (player.avatarRenderState != null && FirstPerson.submit(ps, collector, player.avatarRenderState, partial)) {
            ci.cancel();
            return;
        }
        wingingit$carried = FirstPerson.carry(partial);
        if (wingingit$carried > 0) ps.translate(0, wingingit$carried, 0);
    }

    @Inject(method = "submitHandsWithItems", at = @At("RETURN"))
    private void wingingit$back(float partial, PoseStack ps, SubmitNodeCollector collector, PlayerRenderState player,
                                FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        if (wingingit$carried > 0) ps.translate(0, -wingingit$carried, 0);
        wingingit$carried = 0;
    }
}
//?} else if >=26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.client.FirstPerson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Runs before Punchy (priority 1000), which draws its own hands from the same spot.
@Mixin(value = ItemInHandRenderer.class, priority = 500)
public abstract class FirstPersonHandsMixin {
    @Unique
    private float wingingit$carried;

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void wingingit$bar(float partial, PoseStack ps, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
        if (FirstPerson.flying(partial)) {
            var state = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player).createRenderState(player, partial);
            if (FirstPerson.submit(ps, collector, state, partial)) {
                ci.cancel();
                return;
            }
        }
        wingingit$carried = FirstPerson.carry(partial);
        if (wingingit$carried > 0) ps.translate(0, wingingit$carried, 0);
    }

    @Inject(method = "submitHandsWithItems", at = @At("RETURN"))
    private void wingingit$back(float partial, PoseStack ps, SubmitNodeCollector collector, LocalPlayer player, int light, CallbackInfo ci) {
        if (wingingit$carried > 0) ps.translate(0, -wingingit$carried, 0);
        wingingit$carried = 0;
    }
}
*///?}
