package io.github.profetgit.wingingit.port.neo;

//? if neoforge {
/*import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.port.Fabric;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;

// NeoForge: hands its events to the mod under Fabric's names (port/Fabric)
@Mod(WingingIt.ID)
public final class NeoEntry {
    static Runnable client = () -> {};

    public NeoEntry(IEventBus bus) {
        Fabric.loader = "neoforge";
        Fabric.config = FMLPaths.CONFIGDIR.get();
        Fabric.loaded = id -> ModList.get().isLoaded(id);
        Fabric.toClient = (player, msg) -> PacketDistributor.sendToPlayer(player, msg);
        bus.addListener(RegisterEvent.class, NeoEntry::register);
        bus.addListener(RegisterPayloadHandlersEvent.class, NeoEntry::payloads);
        bus.addListener(BuildCreativeModeTabContentsEvent.class, e -> Fabric.tab(e.getTabKey(), e));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(ServerTickEvent.Post.class, e -> Fabric.serverTick(e.getServer()));
        game.addListener(ServerStoppedEvent.class, e -> Fabric.serverStopped(e.getServer()));
        game.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> Fabric.joined(e.getEntity()));
        game.addListener(PlayerEvent.StartTracking.class, e -> Fabric.tracking(e.getTarget(), e.getEntity()));
        game.addListener(LivingIncomingDamageEvent.class, e -> {
            if (!Fabric.allowed(e.getEntity(), e.getSource(), e.getAmount())) e.setCanceled(true);
        });
        game.addListener(AttackEntityEvent.class, e -> {
            if (!Fabric.attacks(e.getEntity(), e.getTarget())) e.setCanceled(true);
        });
        game.addListener(PlayerInteractEvent.LeftClickBlock.class, e -> {
            if (!Fabric.digs(e.getEntity(), e.getPos(), e.getFace())) e.setCanceled(true);
        });
        game.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            InteractionResult r = Fabric.use(e.getEntity(), e.getHand(), e.getHitVec());
            if (r == null) return;
            e.setCancellationResult(r);
            e.setCanceled(true);
        });
        game.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            InteractionResult r = Fabric.use(e.getEntity(), e.getHand());
            if (r == null) return;
            e.setCancellationResult(r);
            e.setCanceled(true);
        });
        game.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            InteractionResult r = Fabric.use(e.getEntity(), e.getHand(), e.getTarget());
            if (r == null) return;
            e.setCancellationResult(r);
            e.setCanceled(true);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(RegisterEvent event) {
        Fabric.registering(event.getRegistryKey(), () -> client.run(), (id, value) -> event.register((net.minecraft.resources.ResourceKey) event.getRegistryKey(), id, value));
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar to = event.registrar("1");
        for (Fabric.Payload<?> p : Fabric.TO_SERVER.all.values()) add(to, p, true, Fabric.TO_CLIENT.all.containsKey(p.type().id()));
        for (Fabric.Payload<?> p : Fabric.TO_CLIENT.all.values()) if (!Fabric.TO_SERVER.all.containsKey(p.type().id())) add(to, p, false, true);
    }

    private static <T extends CustomPacketPayload> void add(PayloadRegistrar to, Fabric.Payload<T> p, boolean up, boolean down) {
        if (up && down) {
            //? if >=26.1 {
            to.playBidirectional(p.type(), p.codec(), (msg, ctx) -> Fabric.received((ServerPlayer) ctx.player(), msg));
            //?} else {
            /^to.playBidirectional(p.type(), p.codec(), (msg, ctx) -> {
                if (ctx.flow().isServerbound()) Fabric.received((ServerPlayer) ctx.player(), msg);
                else NeoClient.received(msg);
            });
            ^///?}
        } else if (up) to.playToServer(p.type(), p.codec(), (msg, ctx) -> Fabric.received((ServerPlayer) ctx.player(), msg));
        //? if >=26.1 {
        else to.playToClient(p.type(), p.codec());
        //?} else {
        /^else to.playToClient(p.type(), p.codec(), (msg, ctx) -> NeoClient.received(msg));
        ^///?}
    }
}
*///?}
