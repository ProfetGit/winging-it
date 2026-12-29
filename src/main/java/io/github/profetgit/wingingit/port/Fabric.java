package io.github.profetgit.wingingit.port;

import com.mojang.serialization.Codec;
import io.github.profetgit.wingingit.WingingIt;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * NeoForge and Forge only: the few pieces of Fabric's API the mod uses, under the same names, so the mod is written once.
 * dev/port.gradle.kts points the mod's imports here on those loaders; the entry of each loader feeds the events in.
 */
public final class Fabric {
    /** Set by the loader's entry before anything else runs. */
    public static String loader;
    public static Path config;
    public static Predicate<String> loaded;
    public static BiConsumer<ServerPlayer, CustomPacketPayload> toClient;

    private Fabric() {}

    public static final class Event<T> {
        public final List<T> all = new ArrayList<>();

        public void register(T listener) {
            all.add(listener);
        }
    }

    public interface ModInitializer {
        void onInitialize();
    }

    public static final class FabricLoader {
        private static final FabricLoader ONE = new FabricLoader();

        public static FabricLoader getInstance() {
            return ONE;
        }

        public Path getConfigDir() {
            return config;
        }

        public boolean isModLoaded(String id) {
            return loaded.test(id);
        }
    }

    // ---- registries: everything is made at the first register event, each registry gets its own when its turn comes

    private record Entry(ResourceKey<?> registry, Identifier id, Object value) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static final List<Runnable> LATER = new ArrayList<>();
    private static boolean made;

    public static <V, T extends V> T register(Registry<V> registry, Identifier id, T value) {
        ENTRIES.add(new Entry(registry.key(), id, value));
        return value;
    }

    public static <V, T extends V> T register(Registry<V> registry, ResourceKey<V> key, T value) {
        return register(registry, key.identifier(), value);
    }

    /** Runs once the statistics are in their registry. */
    public static void later(Runnable run) {
        LATER.add(run);
    }

    public interface Registrar {
        void add(Identifier id, Supplier<Object> value);
    }

    public static void registering(ResourceKey<?> registry, Runnable client, Registrar to) {
        if (!made) {
            made = true;
            new WingingIt().onInitialize();
            client.run();
        }
        for (Entry e : ENTRIES) if (e.registry == registry) to.add(e.id, () -> e.value);
        if (registry == net.minecraft.core.registries.Registries.CUSTOM_STAT) {
            LATER.forEach(Runnable::run);
            LATER.clear();
        }
    }

    // ---- creative tabs

    private static final Map<ResourceKey<CreativeModeTab>, Event<Consumer<CreativeModeTab.Output>>> TABS = new HashMap<>();

    public static final class CreativeModeTabEvents {
        public static Event<Consumer<CreativeModeTab.Output>> modifyOutputEvent(ResourceKey<CreativeModeTab> tab) {
            return TABS.computeIfAbsent(tab, t -> new Event<>());
        }
    }

    public static final class ItemGroupEvents {
        public static Event<Consumer<CreativeModeTab.Output>> modifyEntriesEvent(ResourceKey<CreativeModeTab> tab) {
            return CreativeModeTabEvents.modifyOutputEvent(tab);
        }
    }

    public static void tab(ResourceKey<CreativeModeTab> tab, CreativeModeTab.Output out) {
        if (TABS.containsKey(tab)) TABS.get(tab).all.forEach(l -> l.accept(out));
    }

    // ---- game events

    public static final class ServerTickEvents {
        public static final Event<Consumer<MinecraftServer>> END_SERVER_TICK = new Event<>();
    }

    public static final class ServerLifecycleEvents {
        public static final Event<Consumer<MinecraftServer>> SERVER_STOPPED = new Event<>();
    }

    public static final class ServerPlayConnectionEvents {
        public interface Join {
            void on(ServerGamePacketListenerImpl handler, Object sender, MinecraftServer server);
        }

        public static final Event<Join> JOIN = new Event<>();
    }

    public static final class EntityTrackingEvents {
        public static final Event<BiConsumer<Entity, ServerPlayer>> START_TRACKING = new Event<>();
    }

    public static final class ServerLivingEntityEvents {
        public interface Allow {
            boolean allow(LivingEntity entity, DamageSource source, float amount);
        }

        public static final Event<Allow> ALLOW_DAMAGE = new Event<>();
    }

    public static final class AttackEntityCallback {
        public interface On {
            InteractionResult on(Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hit);
        }

        public static final Event<On> EVENT = new Event<>();
    }

    public static final class UseEntityCallback {
        public static final Event<AttackEntityCallback.On> EVENT = new Event<>();
    }

    public static final class AttackBlockCallback {
        public interface On {
            InteractionResult on(Player player, Level level, InteractionHand hand, BlockPos pos, Direction side);
        }

        public static final Event<On> EVENT = new Event<>();
    }

    public static final class UseBlockCallback {
        public interface On {
            InteractionResult on(Player player, Level level, InteractionHand hand, BlockHitResult hit);
        }

        public static final Event<On> EVENT = new Event<>();
    }

    public static final class UseItemCallback {
        public interface On {
            //? if >=26.1 {
            InteractionResult on(Player player, Level level, InteractionHand hand);
            //?} else {
            /*net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> on(Player player, Level level, InteractionHand hand);
            *///?}
        }

        public static final Event<On> EVENT = new Event<>();
    }

    public static void serverTick(MinecraftServer server) {
        ServerTickEvents.END_SERVER_TICK.all.forEach(l -> l.accept(server));
    }

    public static void serverStopped(MinecraftServer server) {
        ServerLifecycleEvents.SERVER_STOPPED.all.forEach(l -> l.accept(server));
    }

    public static void joined(Player player) {
        if (player instanceof ServerPlayer p) ServerPlayConnectionEvents.JOIN.all.forEach(l -> l.on(p.connection, null, ((ServerLevel) p.level()).getServer()));
    }

    public static void tracking(Entity entity, Player viewer) {
        if (viewer instanceof ServerPlayer p) EntityTrackingEvents.START_TRACKING.all.forEach(l -> l.accept(entity, p));
    }

    public static boolean allowed(LivingEntity entity, DamageSource source, float amount) {
        for (var l : ServerLivingEntityEvents.ALLOW_DAMAGE.all) if (!l.allow(entity, source, amount)) return false;
        return true;
    }

    /** The first answer that is not "pass", or null: then the game goes on as usual. */
    private static <T> InteractionResult first(Event<T> event, java.util.function.Function<T, InteractionResult> ask) {
        for (T l : event.all) {
            InteractionResult r = ask.apply(l);
            if (r != InteractionResult.PASS) return r;
        }
        return null;
    }

    public static boolean attacks(Player player, Entity entity) {
        return first(AttackEntityCallback.EVENT, l -> l.on(player, player.level(), InteractionHand.MAIN_HAND, entity, null)) == null;
    }

    public static boolean digs(Player player, BlockPos pos, Direction side) {
        return first(AttackBlockCallback.EVENT, l -> l.on(player, player.level(), InteractionHand.MAIN_HAND, pos, side)) == null;
    }

    public static InteractionResult use(Player player, InteractionHand hand, Entity entity) {
        return first(UseEntityCallback.EVENT, l -> l.on(player, player.level(), hand, entity, null));
    }

    public static InteractionResult use(Player player, InteractionHand hand, BlockHitResult hit) {
        return first(UseBlockCallback.EVENT, l -> l.on(player, player.level(), hand, hit));
    }

    public static InteractionResult use(Player player, InteractionHand hand) {
        //? if >=26.1 {
        return first(UseItemCallback.EVENT, l -> l.on(player, player.level(), hand));
        //?} else {
        /*return first(UseItemCallback.EVENT, l -> l.on(player, player.level(), hand).getResult());
        *///?}
    }

    // ---- messages

    public record Payload<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {}

    public static final class PayloadTypeRegistry {
        public final Map<Identifier, Payload<?>> all = new LinkedHashMap<>();

        public static PayloadTypeRegistry serverboundPlay() {
            return TO_SERVER;
        }

        public static PayloadTypeRegistry clientboundPlay() {
            return TO_CLIENT;
        }

        public <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
            all.put(type.id(), new Payload<>(type, codec));
        }
    }

    public static final PayloadTypeRegistry TO_SERVER = new PayloadTypeRegistry(), TO_CLIENT = new PayloadTypeRegistry();

    public static final class ServerPlayNetworking {
        public record Context(MinecraftServer server, ServerPlayer player) {}

        private static final Map<Identifier, BiConsumer<CustomPacketPayload, Context>> ALL = new HashMap<>();

        @SuppressWarnings("unchecked")
        public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, BiConsumer<T, Context> to) {
            ALL.put(type.id(), (BiConsumer<CustomPacketPayload, Context>) (BiConsumer<?, ?>) to);
        }

        public static void send(ServerPlayer player, CustomPacketPayload payload) {
            // stand-in players of tests and other mods have no line to a client
            if (player.connection != null) toClient.accept(player, payload);
        }
    }

    public static void received(ServerPlayer from, CustomPacketPayload payload) {
        var to = ServerPlayNetworking.ALL.get(payload.type().id());
        if (to != null && from != null) to.accept(payload, new ServerPlayNetworking.Context(((ServerLevel) from.level()).getServer(), from));
    }

    /** Forge's channels want one class per message: this one carries them all, both ways. */
    public record Envelope(CustomPacketPayload payload) {
        @SuppressWarnings("unchecked")
        public static void write(Envelope e, RegistryFriendlyByteBuf buf) {
            Identifier id = e.payload.type().id();
            Payload<?> p = TO_SERVER.all.containsKey(id) ? TO_SERVER.all.get(id) : TO_CLIENT.all.get(id);
            buf.writeUtf(id.getPath());
            ((StreamCodec<RegistryFriendlyByteBuf, CustomPacketPayload>) (StreamCodec<?, ?>) p.codec).encode(buf, e.payload);
        }

        @SuppressWarnings("unchecked")
        public static Envelope read(RegistryFriendlyByteBuf buf) {
            Identifier id = WingingIt.id(buf.readUtf(64));
            Payload<?> p = TO_SERVER.all.containsKey(id) ? TO_SERVER.all.get(id) : TO_CLIENT.all.get(id);
            if (p == null) throw new IllegalArgumentException("unknown message " + id);
            return new Envelope(((StreamCodec<RegistryFriendlyByteBuf, CustomPacketPayload>) (StreamCodec<?, ?>) p.codec).decode(buf));
        }
    }

    public static final class PlayerLookup {
        public static Collection<ServerPlayer> tracking(Entity entity) {
            return ((ServerLevel) entity.level()).getChunkSource().chunkMap.getPlayers(entity.chunkPosition(), false);
        }
    }

    // ---- values kept on a player, saved with them (mixin/port/PlayerDataMixin)

    public static final class AttachmentType<T> {
        public Identifier id;
        public Codec<T> codec;
        public boolean keep;

        public AttachmentType<T> persistent(Codec<T> codec) {
            this.codec = codec;
            return this;
        }

        public AttachmentType<T> copyOnDeath() {
            keep = true;
            return this;
        }

        public AttachmentType<T> buildAndRegister(Identifier id) {
            this.id = id;
            ATTACHED.add(this);
            return this;
        }
    }

    public static final List<AttachmentType<?>> ATTACHED = new ArrayList<>();

    public static final class AttachmentRegistry {
        public static <T> AttachmentType<T> create(Identifier id, Consumer<AttachmentType<T>> with) {
            AttachmentType<T> type = new AttachmentType<>();
            with.accept(type);
            return type.buildAndRegister(id);
        }

        public static <T> AttachmentType<T> builder() {
            return new AttachmentType<>();
        }
    }

    public interface Holder {
        Map<AttachmentType<?>, Object> wingingit$attached();
    }

    @SuppressWarnings("unchecked")
    public static <T> T getAttached(ServerPlayer player, AttachmentType<T> type) {
        return (T) ((Holder) player).wingingit$attached().get(type);
    }

    public static <T> T getAttachedOrElse(ServerPlayer player, AttachmentType<T> type, T other) {
        T value = getAttached(player, type);
        return value == null ? other : value;
    }

    public static boolean hasAttached(ServerPlayer player, AttachmentType<?> type) {
        return ((Holder) player).wingingit$attached().containsKey(type);
    }

    public static <T> void setAttached(ServerPlayer player, AttachmentType<T> type, T value) {
        ((Holder) player).wingingit$attached().put(type, value);
    }

    public static void removeAttached(ServerPlayer player, AttachmentType<?> type) {
        ((Holder) player).wingingit$attached().remove(type);
    }
}
