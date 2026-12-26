package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.settings.WingingSettings;
import io.github.profetgit.wingingit.compat.Emf;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.net.GlideRoll;
import io.github.profetgit.wingingit.net.GlideState;
import io.github.profetgit.wingingit.net.WorldWind;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?} else {
/*import io.github.profetgit.wingingit.old.client.OldItem;
import io.github.profetgit.wingingit.old.client.SubmitNodeCollector;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
*///?}
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
//?}
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entry: the glider states the server sends, and everything that is drawn. */
public final class WingingItClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Winging It");
    /** Players said to glide before their own spawn packet came. */
    private static final IntOpenHashSet EARLY = new IntOpenHashSet();

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(GlideState.TYPE, (msg, ctx) -> ctx.client().execute(() -> state(ctx.client(), msg)));
        ClientPlayNetworking.registerGlobalReceiver(GlideRoll.TYPE, (msg, ctx) -> ctx.client().execute(() -> {
            if (ctx.client().level != null && ctx.client().level.getEntity(msg.player()) instanceof Player p && p != ctx.client().player)
                GlidePose.of(p).roll(p, msg.right() ? 1 : -1);
        }));
        ClientPlayNetworking.registerGlobalReceiver(WorldWind.TYPE, (msg, ctx) -> ctx.client().execute(() -> ClientSky.set(msg.seed(), Config.rules(msg.rules()))));
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Player p && EARLY.remove(p.getId())) Glide.of(p).set(true);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            EARLY.clear();
            ClientSky.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(WingingItClient::tick);
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Emf.init());
        //? if >=26.1 {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new GliderLayer(avatar));
        });
        //?} else {
        /*LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer avatar) helper.register(new GliderLayer(avatar));
        });
        // after water, as on the newest game; the buffer is drawn at once so clouds come behind the lines
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
            var buffers = (MultiBufferSource.BufferSource) ctx.consumers();
            Draw d = new Draw(ctx.matrixStack(), new SubmitNodeCollector(buffers));
            WindLines.submit(d);
            TipThreads.submit(d);
            Wake.submit(d);
            buffers.endBatch();
        });
        OldItem.register();
        *///?}
        Hint.init();
        LandingCard.init();
        //? if >=26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            Draw d = new Draw(ctx.poseStack(), ctx.submitNodeCollector());
            WindLines.submit(d);
            TipThreads.submit(d);
            Wake.submit(d);
        });
        //?}
        WingingSettings.register();
        LOG.info("Winging It client loaded");
    }

    private static void state(Minecraft mc, GlideState msg) {
        if (mc.level == null) return;
        if (!(mc.level.getEntity(msg.player()) instanceof Player p)) {
            if (msg.open()) EARLY.add(msg.player());
            else EARLY.remove(msg.player());
            return;
        }
        // your own glider opens and folds here first; the server only ever takes it away
        if (p == mc.player && msg.open()) return;
        Glide g = Glide.of(p);
        g.set(msg.open());
        if (!msg.open()) g.wait = Math.max(g.wait, msg.reopenIn());
    }

    private static void tick(Minecraft mc) {
        Config.poll();
        if (mc.level == null || mc.player == null) {
            WindLines.clear();
            Puffs.clear();
            return;
        }
        if (mc.isPaused()) return;
        Puffs.tick();
        for (Player p : mc.level.players()) {
            Glide.of(p).tick();
            GlidePose.of(p).tick(p);
            //? if <26.1 {
            /*// nobody runs in the air: the model and animation packs make their run from this
            if (GlidePose.of(p).shown()) p.walkAnimation.setSpeed(p.walkAnimation.speed(1) * (1 - GlidePose.of(p).at(1).arms()));
            *///?}
            Wake.tick(p, GlidePose.of(p));
        }
        LocalGlide.tick(mc.player);
        FlightView.tick(mc.player);
        WindLines.tick(mc);
    }
}
