package io.github.profetgit.wingingit.flight;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.net.GlideState;
import io.github.profetgit.wingingit.net.WorldWind;
import io.github.profetgit.wingingit.wind.Sky;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.BiomeManager;

/** The server's side: decides who glides, tells everyone who sees them, and keeps falls and the floating kick off. */
public final class GlideServer {
    private static final Map<ServerLevel, Sky> SKIES = new HashMap<>();
    private static int sent = -1;

    private GlideServer() {}

    /** The wind's own seed: hashed, so the world's seed can't be read from it. */
    static long seed(MinecraftServer server) {
        return BiomeManager.obfuscateSeed(server.overworld().getSeed() ^ 0x57494E47L);
    }

    public static Sky sky(ServerLevel level) {
        return SKIES.computeIfAbsent(level, l -> new Sky(l, seed(l.getServer()), Config.get().rules));
    }

    public static void clear() {
        SKIES.clear();
        sent = -1;
    }

    public static void welcome(ServerPlayer player) {
        ServerPlayNetworking.send(player, new WorldWind(seed(player.level().getServer()), Config.toJson(Config.get().rules)));
    }

    /** Someone starts to see this entity: a late joiner, or a player who came near. */
    public static void seen(Entity entity, ServerPlayer viewer) {
        if (entity instanceof ServerPlayer p && Glide.of(p).open()) ServerPlayNetworking.send(viewer, new GlideState(p.getId(), true));
    }

    public static void request(ServerPlayer player, boolean open) {
        Glide g = Glide.of(player);
        if (!open) {
            close(player, false);
            return;
        }
        if (g.open()) return;
        // half the player's own margin: the server is a few steps behind
        if (g.wait > 2 || Glide.barred(player) || player.onGround()
            || !Glide.room(player, sky(player.level()), g, 1, player.getKnownMovement())) {
            ServerPlayNetworking.send(player, new GlideState(player.getId(), false));
            return;
        }
        g.set(true);
        tell(player, true, false);
    }

    /** Folds it; {@code self} when the player's own game doesn't know yet. */
    public static void close(ServerPlayer player, boolean self) {
        Glide g = Glide.of(player);
        if (!g.open()) return;
        if (g.caught()) player.resetFallDistance();
        g.set(false);
        tell(player, false, self);
    }

    private static void tell(ServerPlayer player, boolean open, boolean self) {
        GlideState msg = new GlideState(player.getId(), open);
        for (ServerPlayer viewer : PlayerLookup.tracking(player)) if (viewer != player) ServerPlayNetworking.send(viewer, msg);
        if (self) ServerPlayNetworking.send(player, msg);
    }

    public static void tick(MinecraftServer server) {
        Config.poll();
        if (sent != Config.generation()) {
            boolean first = sent == -1;
            sent = Config.generation();
            for (Sky s : SKIES.values()) s.set(seed(server), Config.get().rules);
            if (!first) for (ServerPlayer p : server.getPlayerList().getPlayers()) welcome(p);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Glide g = Glide.of(p);
            g.tick();
            if (!g.open()) continue;
            if (Glide.barred(p) || p.onGround() && g.ticks > 3) {
                close(p, true);
                continue;
            }
            // the server keeps falling a player in its own head, 4 blocks a tick in the end, and would call that a landing
            p.setDeltaMovement(p.getKnownMovement());
            if (g.caught()) p.resetFallDistance();
            if (g.ticks % 20 == 0) tell(p, true, false);
            double lift = sky(p.level()).lift(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), Glide.FIRE_RANGE));
            if (g.watch.impossible(p.getX(), p.getY(), p.getZ(), lift)) {
                WingingIt.LOG.info("{} climbed without rising air; glider folded", p.getPlainTextName());
                close(p, true);
            }
        }
    }
}
