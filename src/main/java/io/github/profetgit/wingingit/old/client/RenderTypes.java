package io.github.profetgit.wingingit.old.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** The later game's names for the render types the mod draws with. */
public final class RenderTypes {
    private RenderTypes() {}

    /** Both sides, as the later {@code entity_cutout}. */
    public static RenderType entityCutout(ResourceLocation texture) {
        return RenderType.entityCutoutNoCull(texture);
    }

    public static RenderType entityTranslucent(ResourceLocation texture, boolean outline) {
        return RenderType.entityTranslucent(texture, outline);
    }

    public static RenderType entityTranslucentEmissive(ResourceLocation texture) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    public static RenderType text(ResourceLocation texture) {
        return RenderType.text(texture);
    }
}
