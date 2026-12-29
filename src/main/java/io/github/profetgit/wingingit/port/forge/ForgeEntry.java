package io.github.profetgit.wingingit.port.forge;

//? if forge {
/*import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.port.Fabric;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.SimpleChannel;

// Forge: hands its events to the mod under Fabric's names (port/Fabric)
@Mod(WingingIt.ID)
public final class ForgeEntry {
    static SimpleChannel channel;
    static Runnable client = () -> {};

    public ForgeEntry(FMLJavaModLoadingContext context) {
        Fabric.loader = "forge";
        Fabric.config = FMLPaths.CONFIGDIR.get();
        Fabric.loaded = id -> ModList.isLoaded(id);
        channel = ChannelBuilder.named(WingingIt.id("main")).networkProtocolVersion(1).simpleChannel();
        channel.messageBuilder(Fabric.Envelope.class, net.minecraftforge.network.NetworkProtocol.PLAY).encoder(Fabric.Envelope::write).decoder(Fabric.Envelope::read)
            .consumerMainThread((msg, ctx) -> {
                if (ctx.isServerSide()) Fabric.received(ctx.getSender(), msg.payload());
                else ForgeClient.received(msg.payload());
            }).add();
        Fabric.toClient = (player, msg) -> channel.send(new Fabric.Envelope(msg), PacketDistributor.PLAYER.with(player));
        RegisterEvent.getBus(context.getModBusGroup()).addListener(ForgeEntry::register);
        BuildCreativeModeTabContentsEvent.BUS.addListener(e -> Fabric.tab(e.getTabKey(), e));
        TickEvent.ServerTickEvent.Post.BUS.addListener(e -> Fabric.serverTick(e.server()));
        ServerStoppedEvent.BUS.addListener(e -> Fabric.serverStopped(e.getServer()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(e -> Fabric.joined(e.getEntity()));
        PlayerEvent.StartTracking.BUS.addListener(e -> Fabric.tracking(e.getTarget(), e.getEntity()));
        // a listener that answers true stops the event
        LivingAttackEvent.BUS.addListener(e -> !Fabric.allowed(e.getEntity(), e.getSource(), e.getAmount()));
        AttackEntityEvent.BUS.addListener(e -> !Fabric.attacks(e.getEntity(), e.getTarget()));
        PlayerInteractEvent.LeftClickBlock.BUS.addListener(e -> !Fabric.digs(e.getEntity(), e.getPos(), e.getFace()));
        PlayerInteractEvent.RightClickBlock.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickBlock>) e -> answer(e, Fabric.use(e.getEntity(), e.getHand(), e.getHitVec())));
        PlayerInteractEvent.RightClickItem.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.RightClickItem>) e -> answer(e, Fabric.use(e.getEntity(), e.getHand())));
        PlayerInteractEvent.EntityInteractSpecific.BUS.addListener((java.util.function.Predicate<PlayerInteractEvent.EntityInteractSpecific>) e -> answer(e, Fabric.use(e.getEntity(), e.getHand(), e.getTarget())));
        if (FMLEnvironment.dist.isClient()) ForgeClient.start(context);
    }

    private static boolean answer(PlayerInteractEvent event, InteractionResult result) {
        if (result == null) return false;
        event.setCancellationResult(result);
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(RegisterEvent event) {
        Fabric.registering(event.getRegistryKey(), () -> client.run(),
            (id, value) -> event.register((net.minecraft.resources.ResourceKey) event.getRegistryKey(), id, value));
    }
}
*///?}
