package io.github.profetgit.wingingit.mixin.old;

//? if <26.1 {
/*import io.github.profetgit.wingingit.client.FlightView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The view leans and has weight while you glide; see FlightView.
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private Entity entity;
    @Shadow private boolean detached;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    public abstract net.minecraft.world.phys.Vec3 getPosition();

    @Inject(method = "setup", at = @At("TAIL"))
    private void wingingit$lean(BlockGetter level, Entity at, boolean outside, boolean mirrored, float partial, CallbackInfo ci) {
        if (!(entity instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        float eye = FlightView.eye(partial), roll = FlightView.roll(p, partial, !detached);
        if (Math.abs(eye) > 1e-4f) {
            var here = getPosition();
            setPosition(here.x, here.y + eye, here.z);
        }
        if (Math.abs(roll) < 0.01f) return;
        //? if >=1.21 {
        rotation.rotateZ(-roll * (float) (Math.PI / 180));
        rotation.transform(up.set(0, 1, 0));
        rotation.transform(left.set(-1, 0, 0));
        //?} else {
        /^// this camera looks the other way down its own axis
        rotation.rotateZ(roll * (float) (Math.PI / 180));
        rotation.transform(up.set(0, 1, 0));
        rotation.transform(left.set(1, 0, 0));
        ^///?}
    }

    //? if >=1.21 {
    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float wingingit$back(float far) {
        return entity instanceof LocalPlayer ? far * FlightView.back(1) : far;
    }
    //?} else {
    /^@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(D)D"))
    private double wingingit$back(double far) {
        return entity instanceof LocalPlayer ? far * FlightView.back(1) : far;
    }
    ^///?}
}
*///?}
