package io.github.profetgit.wingingit.old;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;

/** The part of the later game's light helper the mod uses. */
public final class LightCoordsUtil {
    private LightCoordsUtil() {}

    public static int block(int light) {
        return LightTexture.block(light);
    }

    public static int sky(int light) {
        return LightTexture.sky(light);
    }

    public static int getLightCoords(BlockAndTintGetter level, BlockPos pos) {
        return LevelRenderer.getLightColor(level, pos);
    }
}
