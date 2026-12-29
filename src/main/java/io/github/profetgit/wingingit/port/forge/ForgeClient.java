package io.github.profetgit.wingingit.port.forge;

//? if forge {
/*import io.github.profetgit.profetsettings.ProfetSettings;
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
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

// Forge, the client's half (ForgeEntry calls it on a client only)
final class ForgeClient {
    private ForgeClient() {}

    static void start(FMLJavaModLoadingContext context) {
        ForgeEntry.client = () -> new WingingItClient().onInitializeClient();
        FabricClient.toServer = msg -> ForgeEntry.channel.send(new Fabric.Envelope(msg), PacketDistributor.SERVER.noArg());
        //? if >=26.4 {
        AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw().add(WingingIt.id("hud"), (graphics, delta) -> FabricClient.HUD.all.forEach(h -> h.draw(graphics))));
        //?} else {
        /^AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw().add(WingingIt.id("hud"), (graphics, delta) -> FabricClient.HUD.all.forEach(h -> h.draw(graphics, delta))));
        ^///?}
        TickEvent.ClientTickEvent.Post.BUS.addListener(e -> FabricClient.tick());
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> FabricClient.left());
        EntityJoinLevelEvent.BUS.addListener(e -> {
            FabricClient.loaded(e.getEntity());
        });
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> ProfetSettings.screen(parent, WingingIt.ID)));
    }

    static void received(CustomPacketPayload msg) {
        FabricClient.received(msg);
    }
}
*///?}
