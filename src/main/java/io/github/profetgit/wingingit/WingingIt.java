package io.github.profetgit.wingingit;

import io.github.profetgit.wingingit.flight.GlideServer;
import io.github.profetgit.wingingit.item.GliderItem;
import io.github.profetgit.wingingit.net.GlideRequest;
import io.github.profetgit.wingingit.net.GlideState;
import io.github.profetgit.wingingit.net.WorldWind;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry. */
public final class WingingIt implements ModInitializer {
    public static final String ID = "wingingit";
    public static final Logger LOG = LoggerFactory.getLogger("Winging It");
    public static Item GLIDER;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        Config.load();
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("glider"));
        GLIDER = Registry.register(BuiltInRegistries.ITEM, key, new GliderItem(new Item.Properties().setId(key).stacksTo(1)));
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
            .register(out -> out.accept(GLIDER));

        PayloadTypeRegistry.serverboundPlay().register(GlideRequest.TYPE, GlideRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlideState.TYPE, GlideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WorldWind.TYPE, WorldWind.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(GlideRequest.TYPE,
            (msg, ctx) -> ctx.server().execute(() -> GlideServer.request(ctx.player(), msg.open())));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> GlideServer.welcome(handler.getPlayer()));
        EntityTrackingEvents.START_TRACKING.register(GlideServer::seen);
        ServerTickEvents.END_SERVER_TICK.register(GlideServer::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> GlideServer.clear());
        LOG.info("Winging It loaded");
    }
}
