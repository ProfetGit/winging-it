package io.github.profetgit.wingingit.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.wingingit.fx.Light;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A particle takes the light of the cell it is in, so one born or drifting just inside a block
 * (campfire smoke along a wall) turns black in full view. It is lit like the open air around the spot instead.
 */
@Mixin(Particle.class)
public abstract class ParticleLightMixin {
    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;

    //? if >=26.1 {
    @ModifyReturnValue(method = "getLightCoords", at = @At("RETURN"))
    private int wingingit$notBlack(int light) {
    //?} else {
    /*@ModifyReturnValue(method = "getLightColor", at = @At("RETURN"))
    private int wingingit$notBlack(int light) {
    *///?}
        // 0 is no light at all: only then is the cell worth a look
        if (light != 0) return light;
        BlockPos pos = BlockPos.containing(x, y, z);
        return level.getBlockState(pos).canOcclude() ? Light.around(level, pos) : light;
    }
}
