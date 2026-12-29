package io.github.profetgit.wingingit.mixin.port;

//? if >=26.1 {
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** NeoForge and Forge: the glider's pose travels with what is drawn of a player. */
@Mixin(AvatarRenderState.class)
public abstract class PoseStateMixin implements FabricClient.Posed {
    @Unique
    private GlidePose.Shown wingingit$pose;

    @Override
    public GlidePose.Shown wingingit$pose() {
        return wingingit$pose;
    }

    @Override
    public void wingingit$pose(GlidePose.Shown shown) {
        wingingit$pose = shown;
    }
}
//?}
