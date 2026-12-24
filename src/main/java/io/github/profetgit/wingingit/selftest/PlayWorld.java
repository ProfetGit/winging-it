package io.github.profetgit.wingingit.selftest;

import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.wind.Lift;
import io.github.profetgit.wingingit.wind.Wind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Scene {@code mountain}: makes the world the user tries the glider in (dev/testworld/build.py runs it and keeps the
 * save). It takes a seed whose wind stays put for the first 20 minutes, looks for a mountain with a windy side, and
 * starts the player on an edge there with higher ground along the way, a campfire beside them.
 */
final class PlayWorld {
    private record Spot(int x, int y, int z, double score) {}

    private static long seed;
    private static List<Spot> spots = new ArrayList<>();
    private static BlockPos start = BlockPos.ZERO;
    private static float yaw;

    private PlayWorld() {}

    /** The wind of a world seed, the way GlideServer makes it. */
    private static long wind(long world) {
        return BiomeManager.obfuscateSeed(world ^ 0x57494E47L);
    }

    static Script build(Script s) {
        int skip = Integer.getInteger("wingingit.selftest.skip", 0);
        s.run(mc -> {
                seed = seed(skip);
                WingingItClient.LOG.info("[selftest] probe seed {} wind {}", seed, Wind.at(wind(seed), 0));
                TestCompat.createNormalWorld(mc, "mountain", seed);
            })
            .until("world to load", 4000, mc -> mc.player != null && mc.level != null && mc.gui.screen() == null)
            .server(PlayWorld::search)
            .check("found a mountain", mc -> spots.isEmpty() ? "no spot" : null)
            .run(mc -> mc.options.renderDistance().set(12))
            .run(Scenarios.cmd("gamemode spectator @p"))
            .run(mc -> Scenarios.cmd("tp @p " + spots.get(0).x + " " + (spots.get(0).y + 20) + " " + spots.get(0).z).accept(mc))
            .waitTicks(500)
            .server(PlayWorld::settle)
            .check("found an edge", mc -> start.equals(BlockPos.ZERO) ? "no open edge near " + spots.get(0) : null)
            .run(mc -> pack(mc.getSingleplayerServer()))
            .run(Scenarios.cmd("reload")).waitTicks(100)
            .run(Scenarios.cmd("function ride:set")).waitTicks(5)
            .run(Scenarios.cmd("execute as @p run function ride:welcome")).waitTicks(200)
            .check("glider in the hand", mc -> io.github.profetgit.wingingit.flight.Glide.held(mc.player) ? null : "empty hand");
        for (int i = 0; i < 4; i++) {
            int turn = i * 90;
            s.run(mc -> mc.player.setYRot(yaw + turn)).run(mc -> mc.player.setXRot(8)).waitTicks(60);
            Scenarios.still(s, "mountain_" + i);
        }
        s.run(mc -> mc.player.setYRot(yaw + 90)).run(mc -> mc.player.setXRot(-8)).waitTicks(80);
        Scenarios.clip(s, "mountain_clip");
        s.check("rising air ahead", mc -> {
            Vec3 v = Vec3.directionFromRotation(0, yaw);
            double best = 0;
            for (int d = 4; d <= 60; d += 4) best = Math.max(best, ClientSky.of(mc.level).ridge(start.getX() + v.x * d, start.getY() + 2, start.getZ() + v.z * d));
            WingingItClient.LOG.info("[selftest] probe best lift ahead {}", best);
            return best > 1.5 ? null : "best " + best;
        });
        // the way up must be there: air that rises faster than the wing sinks, 40 above the start, within a short flight
        s.check("a climb of 40 is there", mc -> {
            double high = 0;
            Vec3 v = Vec3.directionFromRotation(0, yaw);
            for (int k = -120; k <= 120; k += 6) for (int d = -30; d <= 30; d += 6) for (int up = 0; up <= 90; up += 5)
                if (up > high && ClientSky.of(mc.level).ridge(start.getX() + v.x * d - v.z * k, start.getY() + up, start.getZ() + v.z * d + v.x * k) > 1.8) high = up;
            WingingItClient.LOG.info("[selftest] probe air climbs to {} above the start", high);
            return high >= 45 ? null : "only " + high;
        });
        return s.run(Scenarios.cmd("save-all flush")).waitTicks(60);
    }

    /** A seed whose wind blows well and turns little in the first 20 minutes. */
    private static long seed(int skip) {
        for (long s = 1; s < 3_000_000; s++) {
            Wind.Now a = Wind.at(wind(s), 0);
            boolean good = true;
            for (int t = 0; t <= 24_000 && good; t += 2_000) {
                Wind.Now b = Wind.at(wind(s), t);
                good = b.strength() > 5 && a.x() * b.x() + a.z() * b.z() > Math.cos(Math.toRadians(25));
            }
            if (good && skip-- == 0) return s;
        }
        throw new IllegalStateException("no seed with a steady wind");
    }


    private static int base(ServerLevel level, Map<Long, Integer> seen, double x, double z) {
        int bx = Math.floorDiv((int) x, 8) * 8, bz = Math.floorDiv((int) z, 8) * 8;
        return seen.computeIfAbsent(BlockPos.asLong(bx, 0, bz), k -> level.getChunkSource().getGenerator()
            .getBaseHeight(bx, bz, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()));
    }

    /**
     * From the terrain noise alone: a place on a windy slope, well above the valley in front, with rising air along the
     * slope both ways and ground behind it at least 35 higher, so a climb of 40 is there to be found.
     */
    private static void search(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Wind.Now w = Wind.at(wind(seed), 0);
        Map<Long, Integer> seen = new HashMap<>();
        Lift.Tuning t = new Lift.Tuning();
        Lift.Ground ground = (x, z) -> base(level, seen, x, z);
        long until = System.nanoTime() + 45_000_000_000L;
        spots = new ArrayList<>();
        for (int ring = 0; ring < 130 && System.nanoTime() < until; ring++)
            for (int i = -ring; i <= ring; i++)
                for (int j = -ring; j <= ring; j += Math.abs(i) == ring ? 1 : Math.max(1, 2 * ring)) {
                    int x = i * 64, z = j * 64;
                    if (BARE.stream().noneMatch(level.getUncachedNoiseBiome(x >> 2, 32, z >> 2)::is)) continue;
                    int y = base(level, seen, x, z);
                    if (y < 105) continue;
                    int front = base(level, seen, x - w.x() * 48, z - w.z() * 48), back = -99;
                    for (int d = 16; d <= 64; d += 16) back = Math.max(back, base(level, seen, x + w.x() * d, z + w.z() * d));
                    if (y - front < 30 || back - y < 25) continue;
                    double along = 0;
                    int crest = 0;
                    for (int k = -6; k <= 6; k++) {
                        double px = x - w.x() * 10 - w.z() * k * 16, pz = z - w.z() * 10 + w.x() * k * 16;
                        along += Lift.ridge(t, ground, w, px, y, pz);
                        for (int d = 8; d <= 40; d += 16) crest = Math.max(crest, base(level, seen, px + w.x() * d, pz + w.z() * d));
                    }
                    if (crest - y < 35 || !bare(level, w, x, y, z)) continue;
                    spots.add(new Spot(x, y, z, along / 13 + Math.min(2, (y - front) / 40.0)));
                }
        spots.sort(Comparator.comparingDouble(p -> -p.score));
        WingingItClient.LOG.info("[selftest] probe {} spots, best {}", spots.size(), spots.isEmpty() ? null : spots.subList(0, Math.min(3, spots.size())));
    }

    private static final List<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>> BARE = List.of(Biomes.MEADOW, Biomes.SNOWY_SLOPES,
        Biomes.STONY_PEAKS, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.PLAINS,
        Biomes.CHERRY_GROVE, Biomes.SNOWY_PLAINS, Biomes.WINDSWEPT_SAVANNA, Biomes.SAVANNA_PLATEAU);

    /** Open mountain land here, in front and along the slope: no forest in the way of the view or the wing. */
    private static boolean bare(ServerLevel level, Wind.Now w, int x, int y, int z) {
        int open = 0;
        for (int k = -2; k <= 2; k++)
            for (int d = -48; d <= 32; d += 40) {
                int bx = (int) (x + w.x() * d - w.z() * k * 32), bz = (int) (z + w.z() * d + w.x() * k * 32);
                var biome = level.getUncachedNoiseBiome(bx >> 2, y >> 2, bz >> 2);
                if (BARE.stream().anyMatch(biome::is)) open++;
                else if (k == 0 && d == -8) return false;
            }
        return open >= 11;
    }

    /** In the finished land: solid footing with a clear drop on the windward side. */
    private static void settle(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Wind.Now w = Wind.at(wind(seed), 0);
        Spot c = spots.get(0);
        double best = -1e9;
        for (int dx = -56; dx <= 56; dx += 2)
            for (int dz = -56; dz <= 56; dz += 2) {
                int x = c.x + dx, z = c.z + dz;
                int y = top(level, x, z);
                BlockPos p = new BlockPos(x, y, z);
                if (Math.abs(y - c.y) > 30 || !level.getBlockState(p.below()).isSolidRender() || !level.canSeeSky(p)) continue;
                // room to stand and for the fire
                int flat = 0;
                for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (Math.abs(top(level, x + i, z + j) - y) <= 1) flat++;
                int drop6 = y - top(level, (int) (x - w.x() * 7), (int) (z - w.z() * 7)), drop20 = y - top(level, (int) (x - w.x() * 20), (int) (z - w.z() * 20));
                if (flat < 14 || drop6 < 4) continue;
                // nothing taller than the start in the first stretch of the way out
                boolean clear = true;
                for (int d = 3; d <= 24 && clear; d += 3) for (int k = -1; k <= 1; k++)
                    if (top(level, (int) (x - w.x() * d - w.z() * k * d * 0.4), (int) (z - w.z() * d + w.x() * k * d * 0.4)) > y - 1) clear = false;
                if (!clear) continue;
                double score = flat * 0.6 + Math.min(20, drop6) + Math.min(30, drop20) - Math.hypot(dx, dz) * 0.1;
                if (score > best) {
                    best = score;
                    start = p;
                }
            }
        yaw = (float) Math.toDegrees(Math.atan2(w.x(), -w.z()));
        WingingItClient.LOG.info("[selftest] probe start {} score {} yaw {}", start, best, yaw);
    }

    private static int top(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** The world's own little data pack: puts whoever joins on the edge with a glider, and /trigger top brings them back. */
    private static void pack(MinecraftServer server) {
        String at = start.getX() + ".5 " + start.getY() + " " + start.getZ() + ".5 " + String.format(java.util.Locale.ROOT, "%.0f", yaw) + " 5";
        // the fire goes on level ground behind the player, out of the way of the run-up
        Vec3 back = Vec3.directionFromRotation(0, yaw).scale(-1);
        ServerLevel level = server.overworld();
        BlockPos fire = start;
        double best = 1e9;
        for (int i = -5; i <= 5; i++) for (int j = -5; j <= 5; j++) {
            double far = Math.hypot(i, j);
            if (far < 2.5) continue;
            int y = top(level, start.getX() + i, start.getZ() + j);
            double cost = Math.abs(y - start.getY()) * 4 + Math.abs(far - 4) - (i * back.x + j * back.z) / far;
            if (cost < best) {
                best = cost;
                fire = new BlockPos(start.getX() + i, y, start.getZ() + j);
            }
        }
        BlockState under = level.getBlockState(fire.below());
        String ground = under.is(BlockTags.SNOW) || !under.isSolidRender() ? "setblock " + fire.getX() + " " + (fire.getY() - 1) + " " + fire.getZ() + " stone" : "";
        try {
            Path root = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR).resolve("ride");
            Path fn = root.resolve("data/ride/function"), tag = root.resolve("data/minecraft/tags/function");
            Files.createDirectories(fn);
            Files.createDirectories(tag);
            Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Winging It test mountain\",\"min_format\":88,\"max_format\":999}}");
            Files.writeString(tag.resolve("load.json"), "{\"values\":[\"ride:load\"]}");
            Files.writeString(tag.resolve("tick.json"), "{\"values\":[\"ride:tick\"]}");
            Files.writeString(fn.resolve("load.mcfunction"), "scoreboard objectives add top trigger\n");
            Files.writeString(fn.resolve("tick.mcfunction"), """
                execute as @a[tag=!ride.met] run function ride:welcome
                scoreboard players enable @a top
                execute as @a[scores={top=1..}] run function ride:top
                """);
            Files.writeString(fn.resolve("set.mcfunction"), """
                gamerule advance_time false
                gamerule advance_weather false
                gamerule spawn_monsters false
                gamerule keep_inventory true
                gamerule respawn_radius 0
                time set 3000
                weather clear
                setworldspawn %d %d %d
                %s
                setblock %d %d %d campfire
                """.formatted(start.getX(), start.getY(), start.getZ(), ground, fire.getX(), fire.getY(), fire.getZ()));
            Files.writeString(fn.resolve("welcome.mcfunction"), """
                tag @s add ride.met
                gamemode survival @s
                item replace entity @s weapon.mainhand with wingingit:glider
                function ride:top
                """);
            Files.writeString(fn.resolve("top.mcfunction"), "scoreboard players set @s top 0\ntp @s " + at + "\neffect give @s instant_health 1 10 true\neffect give @s saturation 1 10 true\n");
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
