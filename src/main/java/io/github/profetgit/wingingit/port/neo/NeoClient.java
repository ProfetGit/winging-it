package io.github.profetgit.wingingit.port.neo;

//? if neoforge {
/*import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.port.Fabric;
import io.github.profetgit.wingingit.port.FabricClient;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
//? if >=26.1 {
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
//?} else {
/^import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
^///?}

// NeoForge, the client's half
@Mod(value = WingingIt.ID, dist = Dist.CLIENT)
public final class NeoClient {
    public NeoClient(IEventBus bus, ModContainer container) {
        NeoEntry.client = () -> new WingingItClient().onInitializeClient();
        //? if >=26.1 {
        FabricClient.toServer = msg -> ClientPacketDistributor.sendToServer(msg);
        bus.addListener(RegisterClientPayloadHandlersEvent.class, e -> {
            for (Fabric.Payload<?> p : Fabric.TO_CLIENT.all.values()) e.register(p.type(), (msg, ctx) -> FabricClient.received(msg));
        });
        //?} else {
        /^FabricClient.toServer = msg -> PacketDistributor.sendToServer(msg);
        bus.addListener(ModelEvent.RegisterAdditional.class, e -> FabricClient.MODELS.forEach(id -> e.register(FabricClient.key(id))));
        bus.addListener(RegisterColorHandlersEvent.Item.class, e -> FabricClient.ColorProviderRegistry.ITEM.all.forEach((item, color) -> e.register(color, item)));
        ^///?}
        //? if >=26.4 {
        /^bus.addListener(net.neoforged.neoforge.client.event.RegisterHudLayersEvent.class, e -> e.registerAbove(net.neoforged.neoforge.client.gui.VanillaHudLayers.SELECTED_ITEM_NAME, WingingIt.id("hud"), graphics -> {
            FabricClient.HUD.all.forEach(h -> h.draw(graphics));
        ^///?} else {
        bus.addListener(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent.class, e -> e.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.SELECTED_ITEM_NAME, WingingIt.id("hud"), (graphics, delta) -> {
            FabricClient.HUD.all.forEach(h -> h.draw(graphics, delta));
        //?}
        }));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> FabricClient.tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> FabricClient.left());
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> FabricClient.loaded(e.getEntity()));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> ProfetSettings.screen(parent, WingingIt.ID));
    }

    static void received(CustomPacketPayload msg) {
        FabricClient.received(msg);
    }
}
*///?}
