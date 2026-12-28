package io.github.profetgit.wingingit;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlideServer;
import io.github.profetgit.wingingit.item.GliderItem;
import io.github.profetgit.wingingit.net.GlideHint;
import io.github.profetgit.wingingit.net.GlideRequest;
import io.github.profetgit.wingingit.net.GlideRoll;
import io.github.profetgit.wingingit.net.GlideState;
import io.github.profetgit.wingingit.net.Landed;
import io.github.profetgit.wingingit.net.WorldRules;
import net.fabricmc.api.ModInitializer;
//? if >=26.1 {
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
//?} else {
/*import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
*///?}
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
//?}
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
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
        //? if >=26.1 {
        GLIDER = Registry.register(BuiltInRegistries.ITEM, key, new GliderItem(new Item.Properties().setId(key)
            .durability(GliderItem.DURABILITY).repairable(ItemTags.WOOL).enchantable(1)));
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
            .register(out -> out.accept(GLIDER));
        //?} else {
        /*GLIDER = Registry.register(BuiltInRegistries.ITEM, key, new GliderItem(new Item.Properties().durability(GliderItem.DURABILITY)));
        ItemGroupEvents.modifyEntriesEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
            .register(out -> out.accept(GLIDER));
        // washing the dye out: a tag says so in the newest game, a list before
        //? if >=1.21 {
        net.minecraft.core.cauldron.CauldronInteraction.WATER.map().put(GLIDER, net.minecraft.core.cauldron.CauldronInteraction.DYED_ITEM);
        //?} else {
        /^net.minecraft.core.cauldron.CauldronInteraction.WATER.put(GLIDER, net.minecraft.core.cauldron.CauldronInteraction.DYED_ITEM);
        ^///?}
        *///?}

        PayloadTypeRegistry.serverboundPlay().register(GlideRequest.TYPE, GlideRequest.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(GlideRoll.TYPE, GlideRoll.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlideRoll.TYPE, GlideRoll.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlideState.TYPE, GlideState.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WorldRules.TYPE, WorldRules.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GlideHint.TYPE, GlideHint.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Landed.TYPE, Landed.CODEC);
        GlideServer.register();
        washing();
        //? if <26.1 {
        /*Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("banner"), io.github.profetgit.wingingit.old.BannerRecipe.SERIALIZER);
        *///?}
        busyHands();
        ServerPlayNetworking.registerGlobalReceiver(GlideRequest.TYPE,
            (msg, ctx) -> ctx.server().execute(() -> GlideServer.request(ctx.player(), msg.open())));
        ServerPlayNetworking.registerGlobalReceiver(GlideRoll.TYPE,
            (msg, ctx) -> ctx.server().execute(() -> GlideServer.rolled(ctx.player(), msg.right())));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> GlideServer.joined(handler.getPlayer()));
        EntityTrackingEvents.START_TRACKING.register(GlideServer::seen);
        ServerTickEvents.END_SERVER_TICK.register(GlideServer::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
            !(entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && Glide.of(p).grace > 0));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> GlideServer.clear());
        LOG.info("Winging It loaded");
    }

    /** A water cauldron takes a banner design off again, as it takes the dye. */
    private static void washing() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack held = player.getItemInHand(hand);
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (player.isSpectator() || !held.is(GLIDER) || GliderItem.base(held) == null || !state.is(Blocks.WATER_CAULDRON))
                return InteractionResult.PASS;
            if (!level.isClientSide()) {
                //? if >=1.20.5 {
                held.remove(DataComponents.BASE_COLOR);
                held.set(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
                held.remove(DataComponents.DYED_COLOR);
                //?} else {
                /*held.removeTagKey("BlockEntityTag");
                held.removeTagKey("display");
                *///?}
                LayeredCauldronBlock.lowerFillLevel(state, level, hit.getBlockPos());
                level.playSound(null, hit.getBlockPos(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        });
    }

    /** While the glider is open both hands are on the bar, on the server as much as on the player's own screen. */
    private static void busyHands() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> gate(player));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> gate(player));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> gate(player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> gate(player));
        //? if >=26.1 {
        UseItemCallback.EVENT.register((player, level, hand) -> gate(player));
        //?} else {
        /*UseItemCallback.EVENT.register((player, level, hand) ->
            new net.minecraft.world.InteractionResultHolder<>(gate(player), player.getItemInHand(hand)));
        *///?}
    }

    private static InteractionResult gate(Player player) {
        return Glide.of(player).open() ? InteractionResult.FAIL : InteractionResult.PASS;
    }
}
