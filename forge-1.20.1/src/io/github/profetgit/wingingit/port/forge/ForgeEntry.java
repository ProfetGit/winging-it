package io.github.profetgit.wingingit.port.forge;

import io.github.profetgit.wingingit.WingingIt;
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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

// Forge: hands its events to the mod under Fabric's names (port/Fabric)
@Mod(WingingIt.ID)
public final class ForgeEntry {
    static SimpleChannel channel;
    static Runnable client = () -> {};

    public ForgeEntry() {
        Fabric.loader = "forge";
        Fabric.config = FMLPaths.CONFIGDIR.get();
        Fabric.loaded = id -> ModList.get().isLoaded(id);
        channel = NetworkRegistry.newSimpleChannel(WingingIt.id("main"), () -> "1", "1"::equals, "1"::equals);
        channel.messageBuilder(Fabric.Envelope.class, 0).encoder(Fabric.Envelope::write).decoder(Fabric.Envelope::read)
            .consumerMainThread((msg, ctx) -> {
                if (ctx.get().getDirection().getReceptionSide().isServer()) Fabric.received(ctx.get().getSender(), msg.payload());
                else ForgeClient.received(msg.payload());
            }).add();
        Fabric.toClient = (player, msg) -> channel.send(PacketDistributor.PLAYER.with(() -> player), new Fabric.Envelope(msg));
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus(), game = MinecraftForge.EVENT_BUS;
        bus.addListener((RegisterEvent e) -> register(e));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> Fabric.tab(e.getTabKey(), e));
        game.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) Fabric.serverTick(e.getServer());
        });
        game.addListener((ServerStoppedEvent e) -> Fabric.serverStopped(e.getServer()));
        game.addListener((PlayerEvent.PlayerLoggedInEvent e) -> Fabric.joined(e.getEntity()));
        game.addListener((PlayerEvent.StartTracking e) -> Fabric.tracking(e.getTarget(), e.getEntity()));
        game.addListener((LivingAttackEvent e) -> {
            if (!Fabric.allowed(e.getEntity(), e.getSource(), e.getAmount())) e.setCanceled(true);
        });
        game.addListener((AttackEntityEvent e) -> {
            if (!Fabric.attacks(e.getEntity(), e.getTarget())) e.setCanceled(true);
        });
        game.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (!Fabric.digs(e.getEntity(), e.getPos(), e.getFace())) e.setCanceled(true);
        });
        game.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (answer(e, Fabric.use(e.getEntity(), e.getHand(), e.getHitVec()))) e.setCanceled(true);
        });
        game.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (answer(e, Fabric.use(e.getEntity(), e.getHand()))) e.setCanceled(true);
        });
        game.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (answer(e, Fabric.use(e.getEntity(), e.getHand(), e.getTarget()))) e.setCanceled(true);
        });
        game.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (answer(e, Fabric.use(e.getEntity(), e.getHand(), e.getTarget()))) e.setCanceled(true);
        });
        if (FMLEnvironment.dist.isClient()) ForgeClient.start(bus);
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
