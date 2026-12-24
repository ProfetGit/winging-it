package io.github.profetgit.wingingit.old.client;

import io.github.profetgit.wingingit.client.GlidePose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

/** What a player looks like right now, for the settings previews and your own two arms: the fields the mod reads. */
public final class AvatarRenderState {
    public record Body(ResourceLocation texturePath) {}

    public record Skin(Body body, boolean slim) {}

    public Skin skin;
    public int lightCoords;
    public boolean isInvisible, showLeftSleeve = true, showRightSleeve = true;
    public float bodyRot, ageInTicks, walkAnimationPos, walkAnimationSpeed;
    /** You, when the state is of the player at this computer. */
    public @Nullable AbstractClientPlayer player;
    private GlidePose.@Nullable Shown glide;

    public void setData(RenderStateDataKey<GlidePose.Shown> key, GlidePose.@Nullable Shown shown) {
        glide = shown;
    }

    public GlidePose.@Nullable Shown getData(RenderStateDataKey<GlidePose.Shown> key) {
        return glide;
    }
}
