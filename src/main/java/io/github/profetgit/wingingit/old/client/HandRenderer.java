package io.github.profetgit.wingingit.old.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Your bare arms. In a world it is the game's own player renderer that draws them; on the settings screen there may be
 * no player yet, so there a model of the same shape does.
 */
public final class HandRenderer {
    /** The game's own arm renderer poses the model first; the glider's pose must stay out of it. */
    public static boolean drawing;

    private static PlayerModel<LivingEntity> wide, slim;

    private final AvatarRenderState state;

    private HandRenderer(AvatarRenderState state) {
        this.state = state;
    }

    public static HandRenderer of(AvatarRenderState state) {
        return new HandRenderer(state);
    }

    /** You, as the newest game's render state would tell it. */
    public static AvatarRenderState state(AbstractClientPlayer p, int light) {
        AvatarRenderState s = new AvatarRenderState();
        //? if >=1.21 {
        ResourceLocation texture = p.getSkin().texture();
        boolean thin = p.getSkin().model().id().equals("slim");
        //?} else {
        /*ResourceLocation texture = p.getSkinTextureLocation();
        boolean thin = p.getModelName().equals("slim");
        *///?}
        s.skin = new AvatarRenderState.Skin(new AvatarRenderState.Body(texture), thin);
        s.lightCoords = light;
        s.isInvisible = p.isInvisible();
        s.showLeftSleeve = p.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        s.showRightSleeve = p.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        s.player = p;
        return s;
    }

    /** A player model with nobody in it: the skin's shape, arms down. */
    static PlayerModel<LivingEntity> model(boolean thin) {
        PlayerModel<LivingEntity> m = thin ? slim : wide;
        if (m == null) {
            m = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(thin ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), thin);
            if (thin) slim = m;
            else wide = m;
        }
        return m;
    }

    public void renderRightHand(PoseStack ps, SubmitNodeCollector out, int light, ResourceLocation texture, boolean sleeve) {
        render(ps, out, light, texture, true, sleeve);
    }

    public void renderLeftHand(PoseStack ps, SubmitNodeCollector out, int light, ResourceLocation texture, boolean sleeve) {
        render(ps, out, light, texture, false, sleeve);
    }

    private void render(PoseStack ps, SubmitNodeCollector out, int light, ResourceLocation texture, boolean right, boolean sleeve) {
        AbstractClientPlayer p = state.player;
        if (p != null && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r) {
            drawing = true;
            try {
                if (right) r.renderRightHand(ps, out.buffers(), light, p);
                else r.renderLeftHand(ps, out.buffers(), light, p);
            } finally {
                drawing = false;
            }
            return;
        }
        PlayerModel<LivingEntity> m = model(state.skin.slim());
        ModelPart arm = right ? m.rightArm : m.leftArm, over = right ? m.rightSleeve : m.leftSleeve;
        arm.resetPose();
        arm.visible = true;
        arm.zRot = right ? 0.1f : -0.1f;
        over.copyFrom(arm);
        over.visible = sleeve;
        arm.render(ps, out.buffers().getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
        over.render(ps, out.buffers().getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
    }
}
