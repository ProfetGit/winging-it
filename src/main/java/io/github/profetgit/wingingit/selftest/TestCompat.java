package io.github.profetgit.wingingit.selftest;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//? if <1.21.2 {
/*import java.util.List;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
*///?}
//? if <1.20.5 {
/*import com.mojang.serialization.Lifecycle;
import net.minecraft.core.MappedRegistry;
*///?} else if <1.21.2 {
/*import java.util.Map;
*///?}

/**
 * What the test driver does differently across Minecraft versions, so a port (tools/Backport, the port skill) touches
 * this file only. Branches from mods/SnappyBlocks' TestCompat (verified on 26.3 and 1.21.1).
 */
final class TestCompat {
    private TestCompat() {}

    static void createWorld(Minecraft mc, String name) {
//? if >=1.21.2 {
        mc.createWorldOpenFlows().createFreshLevel(name,
            new LevelSettings(name, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
            new WorldOptions(42L, false, false), WorldPresets::createTestWorldDimensions, mc.gui.screen());
//?} else {
/*        mc.createWorldOpenFlows().createFreshLevel(name,
            new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
            new WorldOptions(42L, false, false), TestCompat::testDimensions, mc.gui.screen());
*///?}
    }

//? if <1.21.2 {
    /*// the newer game's test world, which every scene is written for: a flat desert, and a flat Nether and End
    private static WorldDimensions testDimensions(RegistryAccess access) {
        LevelStem overworld = flat(access, BuiltinDimensionTypes.OVERWORLD, Biomes.DESERT, Blocks.SANDSTONE, 67);
        LevelStem nether = flat(access, BuiltinDimensionTypes.NETHER, Biomes.BASALT_DELTAS, Blocks.BASALT, 3);
        LevelStem end = flat(access, BuiltinDimensionTypes.END, Biomes.THE_END, Blocks.END_STONE, 3);
        //? if >=1.20.5 {
        return new WorldDimensions(Map.of(LevelStem.OVERWORLD, overworld, LevelStem.NETHER, nether, LevelStem.END, end));
        //?} else {
        /^MappedRegistry<LevelStem> stems = new MappedRegistry<>(Registries.LEVEL_STEM, Lifecycle.stable());
        stems.register(LevelStem.OVERWORLD, overworld, Lifecycle.stable());
        stems.register(LevelStem.NETHER, nether, Lifecycle.stable());
        stems.register(LevelStem.END, end, Lifecycle.stable());
        return new WorldDimensions(stems.freeze());
        ^///?}
    }

    private static LevelStem flat(RegistryAccess access, ResourceKey<DimensionType> type, ResourceKey<Biome> biome, Block block, int height) {
        var biomes = access.lookupOrThrow(Registries.BIOME);
        FlatLevelGeneratorSettings settings = FlatLevelGeneratorSettings
            .getDefault(biomes, access.lookupOrThrow(Registries.STRUCTURE_SET), access.lookupOrThrow(Registries.PLACED_FEATURE))
            .withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.BEDROCK), new FlatLayerInfo(height, block)), Optional.empty(), biomes.getOrThrow(biome));
        return new LevelStem(access.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(type), new FlatLevelSource(settings));
    }*///?}

    static void createNormalWorld(Minecraft mc, String name, long seed) {
        mc.createWorldOpenFlows().createFreshLevel(name,
//? if >=1.21.2 {
            new LevelSettings(name, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
//?} else {
/*            new LevelSettings(name, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
*///?}
            new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions, mc.gui.screen());
    }

    /** The drop key's own call, without the key. */
    static void dropHeld(Minecraft mc) {
//? if >=26.1 {
        mc.gameMode.dropItem(mc.player, false);
//?} else {
/*        mc.player.drop(false);
*///?}
    }

    /** A scene's command as this version says it: rules, a boat and item data had other names before. */
    static String command(String line) {
//? if >=1.21.11 {
        return line;
//?} else {
/*        line = line.replace("show_advancement_messages", "announceAdvancements").replace("fall_damage", "fallDamage")
            .replace("send_command_feedback", "sendCommandFeedback").replace("oak_boat", "boat");
        //? if <1.20.5 {
        /^line = line.replace("glider[dyed_color=11546150]", "glider{display:{color:11546150}}")
            .replace("glider[damage=200,enchantments={mending:1}]", "glider{Damage:200,Enchantments:[{id:\"minecraft:mending\",lvl:1s}]}")
            .replaceAll("glider\\[damage=(\\d+)\\]", "glider{Damage:$1}");
        // no tick command yet: the flight just takes its own time
        if (line.startsWith("tick ")) return "seed";
        ^///?}
        return line;
*///?}
    }

    /** Warm client: closes the current world and returns towards the title screen. */
    static void leaveWorld(Minecraft mc) {
        var msg = net.minecraft.network.chat.Component.literal("self-test rerun");
//? if >=1.21.9 {
        mc.disconnectFromWorld(msg);
//?} else if >=1.21.2 {
/*        mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(msg), false);
*///?} else if >=1.21 {
/*        mc.level.disconnect();
        mc.disconnect(new net.minecraft.client.gui.screens.GenericMessageScreen(msg));
*///?} else {
/*        mc.level.disconnect();
        mc.clearLevel(new net.minecraft.client.gui.screens.GenericMessageScreen(msg));
*///?}
    }

    static void screenshot(RenderTarget target, Consumer<NativeImage> then) {
//? if >=1.21.2 {
        Screenshot.takeScreenshot(target, then);
//?} else {
/*        then.accept(Screenshot.takeScreenshot(target));
*///?}
    }

    /** The generator's own biome at a block, without loading the chunk. */
    static net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome(net.minecraft.server.level.ServerLevel level, int x, int y, int z) {
//? if >=26.4 {
        /*return level.getUncachedBiome(x, y, z);
*///?} else {
        return level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2);
//?}
    }

    static String versionName() {
//? if >=1.21.6 {
        return net.minecraft.SharedConstants.getCurrentVersion().name();
//?} else {
/*        return net.minecraft.SharedConstants.getCurrentVersion().getName();
*///?}
    }
}
