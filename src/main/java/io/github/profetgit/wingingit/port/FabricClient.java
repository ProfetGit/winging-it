package io.github.profetgit.wingingit.port;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.wingingit.port.Fabric.Event;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
//? if >=26.1 {
import io.github.profetgit.wingingit.client.GlidePose;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
*///?}
//? if >=1.21 {
import net.minecraft.client.DeltaTracker;
//?}

/** The client's half of {@link Fabric}. */
public final class FabricClient {
    public static Consumer<CustomPacketPayload> toServer;
    private static boolean started;

    private FabricClient() {}

    public interface ClientModInitializer {
        void onInitializeClient();
    }

    // ---- messages

    public static final class ClientPlayNetworking {
        public record Context(Minecraft client) {}

        private static final Map<Identifier, BiConsumer<CustomPacketPayload, Context>> ALL = new HashMap<>();

        @SuppressWarnings("unchecked")
        public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, BiConsumer<T, Context> to) {
            ALL.put(type.id(), (BiConsumer<CustomPacketPayload, Context>) (BiConsumer<?, ?>) to);
        }

        public static void send(CustomPacketPayload payload) {
            toServer.accept(payload);
        }
    }

    public static void received(CustomPacketPayload payload) {
        var to = ClientPlayNetworking.ALL.get(payload.type().id());
        if (to != null) to.accept(payload, new ClientPlayNetworking.Context(Minecraft.getInstance()));
    }

    // ---- game events

    public static final class ClientTickEvents {
        public static final Event<Consumer<Minecraft>> END_CLIENT_TICK = new Event<>();
    }

    public static final class ClientLifecycleEvents {
        public static final Event<Consumer<Minecraft>> CLIENT_STARTED = new Event<>();
    }

    public static final class ClientEntityEvents {
        public static final Event<BiConsumer<Entity, ClientLevel>> ENTITY_LOAD = new Event<>();
    }

    public static final class ClientPlayConnectionEvents {
        public static final Event<BiConsumer<Object, Minecraft>> DISCONNECT = new Event<>();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            started = true;
            ClientLifecycleEvents.CLIENT_STARTED.all.forEach(l -> l.accept(mc));
        }
        ClientTickEvents.END_CLIENT_TICK.all.forEach(l -> l.accept(mc));
    }

    public static void loaded(Entity entity) {
        if (entity.level() instanceof ClientLevel level) ClientEntityEvents.ENTITY_LOAD.all.forEach(l -> l.accept(entity, level));
    }

    public static void left() {
        ClientPlayConnectionEvents.DISCONNECT.all.forEach(l -> l.accept(null, Minecraft.getInstance()));
    }

    // ---- the wing on a player's body (mixin/port/PlayerLayerMixin)

    public interface Layers {
        void register(RenderLayer<?, ?> layer);
    }

    public interface AddLayers {
        void on(Object type, LivingEntityRenderer<?, ?/*? if >=26.1 {*/, ?/*?}*/> renderer, Layers helper, Object context);
    }

    public static final class LivingEntityRenderLayerRegistrationCallback {
        public static final Event<AddLayers> EVENT = new Event<>();
    }

    public static final class LivingEntityFeatureRendererRegistrationCallback {
        public static final Event<AddLayers> EVENT = LivingEntityRenderLayerRegistrationCallback.EVENT;
    }

    public static void layers(LivingEntityRenderer<?, ?/*? if >=26.1 {*/, ?/*?}*/> renderer, Layers to) {
        LivingEntityRenderLayerRegistrationCallback.EVENT.all.forEach(l -> l.on(null, renderer, to, null));
    }

    //? if >=26.1 {
    public static final class RenderStateDataKey<T> {
        public static <T> RenderStateDataKey<T> create(Supplier<String> name) {
            return new RenderStateDataKey<>();
        }
    }

    public interface Posed {
        GlidePose.Shown wingingit$pose();

        void wingingit$pose(GlidePose.Shown shown);
    }

    public static GlidePose.Shown data(Object state) {
        return ((Posed) state).wingingit$pose();
    }

    public static void data(Object state, GlidePose.Shown shown) {
        ((Posed) state).wingingit$pose(shown);
    }

    // ---- drawing in the world (mixin/port/LevelDrawMixin)

    public static final class LevelRenderEvents {
        public record Context(PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {}

        public static final Event<Consumer<Context>> COLLECT_SUBMITS = new Event<>();
    }

    public static void submit(SubmitNodeCollector to) {
        LevelRenderEvents.COLLECT_SUBMITS.all.forEach(l -> l.accept(new LevelRenderEvents.Context(new PoseStack(), to)));
    }
    //?} else {
    /*public static final class WorldRenderEvents {
        public record Context(PoseStack matrixStack, MultiBufferSource consumers) {}

        public static final Event<Consumer<Context>> AFTER_TRANSLUCENT = new Event<>();
    }

    public static void draw(PoseStack ps) {
        var ctx = new WorldRenderEvents.Context(ps, Minecraft.getInstance().renderBuffers().bufferSource());
        WorldRenderEvents.AFTER_TRANSLUCENT.all.forEach(l -> l.accept(ctx));
    }
    *///?}

    // ---- on the screen

    public interface Hud {
        //? if >=26.4 {
        /*void draw(GuiGraphicsExtractor graphics);
        *///?} else if >=26.1 {
        void draw(GuiGraphicsExtractor graphics, DeltaTracker delta);
        //?} else if >=1.21 {
        /*void draw(GuiGraphics graphics, DeltaTracker delta);
        *///?} else {
        /*void draw(GuiGraphics graphics, float delta);
        *///?}
    }

    public static final Event<Hud> HUD = new Event<>();

    //? if >=26.1 {
    public static final class VanillaHudElements {
        public static final Identifier HELD_ITEM_TOOLTIP = null;
    }

    public static final class HudElementRegistry {
        public static void attachElementAfter(Identifier after, Identifier id, Hud hud) {
            HUD.register(hud);
        }
    }
    //?} else {
    /*public static final class HudRenderCallback {
        public static final Event<Hud> EVENT = HUD;
    }

    // ---- the item's own look (mixin/port/ItemModelMixin)

    public interface ItemDraw {
        void render(ItemStack stack, ItemDisplayContext mode, PoseStack ps, MultiBufferSource buffers, int light, int overlay);
    }

    public static final class BuiltinItemRendererRegistry {
        public static final BuiltinItemRendererRegistry INSTANCE = new BuiltinItemRendererRegistry();
        private final Map<Item, ItemDraw> all = new HashMap<>();

        public void register(Item item, ItemDraw draw) {
            all.put(item, draw);
        }
    }

    public static boolean item(ItemStack stack, ItemDisplayContext mode, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        ItemDraw draw = BuiltinItemRendererRegistry.INSTANCE.all.get(stack.getItem());
        if (draw == null) return false;
        draw.render(stack, mode, ps, buffers, light, overlay);
        return true;
    }

    public static final class ColorProviderRegistry {
        public static final Colors ITEM = new Colors();
    }

    public static final class Colors {
        public final Map<Item, net.minecraft.client.color.item.ItemColor> all = new HashMap<>();

        public void register(net.minecraft.client.color.item.ItemColor color, Item item) {
            all.put(item, color);
        }
    }

    public static final List<Identifier> MODELS = new java.util.ArrayList<>();

    public static final class ModelLoadingPlugin {
        public interface Context {
            void addModels(Identifier... ids);
        }

        public static void register(Consumer<Context> plugin) {
            plugin.accept(ids -> MODELS.addAll(List.of(ids)));
        }
    }

    //? if >=1.21 {
    /^public static net.minecraft.client.resources.model.ModelResourceLocation key(Identifier id) {
        return new net.minecraft.client.resources.model.ModelResourceLocation(id, "standalone");
    }
    ^///?} else {
    /^public static Identifier key(Identifier id) {
        return id;
    }
    ^///?}

    public static BakedModel model(Identifier id) {
        return Minecraft.getInstance().getModelManager().getModel(key(id));
    }
    *///?}
}
