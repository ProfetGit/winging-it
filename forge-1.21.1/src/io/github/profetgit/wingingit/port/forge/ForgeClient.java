package io.github.profetgit.wingingit.port.forge;

import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.port.Fabric;
import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;

// Forge, the client's half (ForgeEntry calls it on a client only)
final class ForgeClient {
    private ForgeClient() {}

    static void start(IEventBus bus) {
        ForgeEntry.client = () -> new WingingItClient().onInitializeClient();
        FabricClient.toServer = msg -> ForgeEntry.channel.send(new Fabric.Envelope(msg), PacketDistributor.SERVER.noArg());
        bus.addListener((AddGuiOverlayLayersEvent e) -> e.getLayeredDraw().add(WingingIt.id("hud"), (graphics, delta) -> FabricClient.HUD.all.forEach(h -> h.draw(graphics, delta))));
        bus.addListener((ModelEvent.RegisterAdditional e) -> FabricClient.MODELS.forEach(id -> e.register(FabricClient.key(id))));
        bus.addListener((RegisterColorHandlersEvent.Item e) -> FabricClient.ColorProviderRegistry.ITEM.all.forEach((item, color) -> e.register(color, item)));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post e) -> FabricClient.tick());
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> FabricClient.left());
        MinecraftForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> FabricClient.loaded(e.getEntity()));
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> ProfetSettings.screen(parent, WingingIt.ID)));
    }

    static void received(CustomPacketPayload msg) {
        FabricClient.received(msg);
    }
}
