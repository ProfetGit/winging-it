package io.github.profetgit.wingingit.flight;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.net.GlideHint;
import io.github.profetgit.wingingit.net.GlideRoll;
import io.github.profetgit.wingingit.net.GlideState;
import io.github.profetgit.wingingit.net.Landed;
import io.github.profetgit.wingingit.net.WorldWind;
import io.github.profetgit.wingingit.wind.Sky;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.BiomeManager;

/** The server's side: decides who glides, tells everyone who sees them, and keeps falls and the floating kick off. */
public final class GlideServer {
    /** A hit this hard folds the glider: 4 hearts. */
    private static final float HARD_HIT = 8;
    /** Ticks of safe falling after rejoining mid-flight. */
    private static final int GRACE = 60;
    /** Ticks on the ground or in water before the server folds a glider by itself. */
    private static final int DOWN = 8;
    /** Ticks of flight that cost one point of wear. */
    private static final int WEAR_EVERY = 40;
    /** A flight longer than this gets the landing card. */
    private static final double CARD = 200;

    /** On the player: the flight under way, and whether the hint was shown. */
    //? if >=26.1 {
    public static final AttachmentType<Trip> TRIP = AttachmentRegistry.create(WingingIt.id("trip"), b -> b.persistent(Trip.CODEC));
    public static final AttachmentType<Boolean> HINTED = AttachmentRegistry.create(WingingIt.id("hinted"),
        b -> b.persistent(Codec.BOOL).copyOnDeath());
    public static final AttachmentType<Boolean> ROLL_HINTED = AttachmentRegistry.create(WingingIt.id("roll_hinted"),
        b -> b.persistent(Codec.BOOL).copyOnDeath());
    /** On the player: blocks of the farthest flight that ended on the feet. */
    public static final AttachmentType<Integer> BEST = AttachmentRegistry.create(WingingIt.id("best"), b -> b.persistent(Codec.INT).copyOnDeath());
    //?} else {
    /*public static final AttachmentType<Trip> TRIP = AttachmentRegistry.<Trip>builder().persistent(Trip.CODEC)
        .buildAndRegister(WingingIt.id("trip"));
    public static final AttachmentType<Boolean> HINTED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath()
        .buildAndRegister(WingingIt.id("hinted"));
    public static final AttachmentType<Boolean> ROLL_HINTED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath()
        .buildAndRegister(WingingIt.id("roll_hinted"));
    public static final AttachmentType<Integer> BEST = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath()
        .buildAndRegister(WingingIt.id("best"));
    *///?}
    /** Ticks into a flight before the word about the barrel roll. */
    private static final int ROLL_TIP = 100;
    public static final Identifier GLIDE_ONE_CM = WingingIt.id("glide_one_cm");
    public static final FlightTrigger FLIGHT = new FlightTrigger();

    private static final Map<ServerLevel, Sky> SKIES = new HashMap<>();
    private static int sent = -1;

    private GlideServer() {}

    public static void register() {
        Registry.register(BuiltInRegistries.CUSTOM_STAT, GLIDE_ONE_CM, GLIDE_ONE_CM);
        Stats.CUSTOM.get(GLIDE_ONE_CM, StatFormatter.DISTANCE);
        //? if >=1.20.5 {
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, WingingIt.id("flight"), FLIGHT);
        //?} else {
        /*net.minecraft.advancements.CriteriaTriggers.register(FLIGHT);
        *///?}
    }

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

    /** Joining: a player who left mid-flight comes back falling, and is not hurt for it for a moment. */
    public static void joined(ServerPlayer player) {
        welcome(player);
        Trip trip = player.getAttached(TRIP);
        if (trip == null || !trip.open) return;
        trip.open = false;
        Glide.of(player).grace = GRACE;
        player.resetFallDistance();
    }

    /** Someone starts to see this entity: a late joiner, or a player who came near. */
    public static void seen(Entity entity, ServerPlayer viewer) {
        if (entity instanceof ServerPlayer p && Glide.of(p).open()) ServerPlayNetworking.send(viewer, new GlideState(p.getId(), true, 0));
    }

    public static void request(ServerPlayer player, boolean open) {
        Glide g = Glide.of(player);
        if (!open) {
            close(player, false);
            return;
        }
        if (g.open()) return;
        // half the player's own margin: the server is a few steps behind
        if (g.wait > 2 || Glide.barred(player) || Glide.ready(player) == null || player.onGround()
            || !Glide.room(player, sky(player.level()), g, 1, moving(player))) {
            ServerPlayNetworking.send(player, new GlideState(player.getId(), false, g.wait));
            return;
        }
        player.stopUsingItem();
        g.set(true);
        Trip trip = player.getAttached(TRIP);
        if (trip == null) player.setAttached(TRIP, trip = new Trip(Trip.takeOff(g.ground, player.getY())));
        trip.open = true;
        tell(player, true, false);
    }

    /** How the player's own game says it moves. */
    private static net.minecraft.world.phys.Vec3 moving(ServerPlayer player) {
        //? if >=1.21 {
        return player.getKnownMovement();
        //?} else {
        /*return ((io.github.profetgit.wingingit.old.KnownMovement) player.connection).wingingit$known();
        *///?}
    }

    /** Folds it; {@code self} when the player's own game doesn't know yet. */
    public static void close(ServerPlayer player, boolean self) {
        close(player, self, Glide.REOPEN);
    }

    private static void close(ServerPlayer player, boolean self, int wait) {
        Glide g = Glide.of(player);
        if (!g.open()) return;
        if (g.caught()) player.resetFallDistance();
        g.set(false);
        g.wait = wait;
        Trip trip = player.getAttached(TRIP);
        if (trip != null) {
            trip.open = false;
            trip.pause();
        }
        tell(player, false, self);
    }

    /** Teleported or sent to another dimension: the flight is over, with nothing to show for it. */
    public static void moved(ServerPlayer player) {
        close(player, true);
        player.removeAttached(TRIP);
        Glide.of(player).ground = Double.NaN;
    }

    /** A barrel roll is only looks to everyone else: passed on, no more often than one can be flown. */
    public static void rolled(ServerPlayer player, boolean right) {
        Glide g = Glide.of(player);
        if (!g.open() || player.tickCount - g.rolled < 12) return;
        g.rolled = player.tickCount;
        player.setAttached(ROLL_HINTED, true);
        GlideRoll msg = new GlideRoll(player.getId(), right);
        for (ServerPlayer viewer : PlayerLookup.tracking(player)) if (viewer != player) ServerPlayNetworking.send(viewer, msg);
    }

    /** {@code lost}: health and absorption the hit took. */
    public static void hurt(ServerPlayer player, float lost) {
        if (lost >= HARD_HIT - 0.001F) close(player, true, Glide.REOPEN_HIT);
    }

    private static void tell(ServerPlayer player, boolean open, boolean self) {
        GlideState msg = new GlideState(player.getId(), open, Glide.of(player).wait);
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
            if (p.onGround()) g.ground = p.getY();
            //? if >=26.1 {
            boolean loaded = p.connection.hasClientLoaded();
            //?} else {
            /*// not told before 1.21.4: it has had a moment in the world
            boolean loaded = p.tickCount > 20;
            *///?}
            if (g.grace > 0 && loaded) {
                g.grace--;
                p.resetFallDistance();
            }
            if (p.tickCount % 20 == 0) hint(p);
            if (g.open()) {
                // the player's own game says when it has landed; this is for when it doesn't, and lets skips over land and water pass
                g.down = p.onGround() && g.ticks > 3 || p.isInWater() || p.isInLava() ? g.down + 1 : 0;
                if (Glide.grounded(p) || g.down > DOWN) close(p, true);
                else fly(p, g);
            }
            if (!g.open()) land(p);
        }
    }

    private static void fly(ServerPlayer p, Glide g) {
        // the server keeps falling a player in its own head, 4 blocks a tick in the end, and would call that a landing
        p.setDeltaMovement(moving(p));
        // while it opens, a landing hurts by the speed that is left, not by the whole fall before it
        if (g.caught()) p.resetFallDistance();
        //? if >=26.1 {
        else p.fallDistance = Math.min(p.fallDistance, GlidePhysics.worth(moving(p).y * 20));
        //?} else {
        /*else p.fallDistance = (float) Math.min(p.fallDistance, GlidePhysics.worth(moving(p).y * 20));
        *///?}
        if (g.ticks % 20 == 0) tell(p, true, false);
        double lift = sky(p.level()).lift(p.getX(), p.getY(), p.getZ(), g.fires.near(p.level(), p.getX(), p.getZ(), Glide.FIRE_RANGE));
        if (g.watch.impossible(p.getX(), p.getY(), p.getZ(), lift)) {
            WingingIt.LOG.info("{} climbed without rising air; glider folded", p.getPlainTextName());
            close(p, true);
            return;
        }
        if (Config.get().rules.wear && ++g.air >= WEAR_EVERY) {
            g.air = 0;
            // stops one point short of breaking, and leaves creative and Unbreaking to the game
            //? if >=26.1 {
            g.stack().hurtWithoutBreaking(1, p);
            //?} else if >=1.20.5 {
            /*g.stack().hurtAndBreak(1, p.serverLevel(), p, item -> {});
            *///?} else {
            /*if (!p.isCreative()) g.stack().hurt(1, p.getRandom(), p);
            *///?}
        }
        if (g.ticks == ROLL_TIP && !p.hasAttached(ROLL_HINTED) && room(p)) {
            p.setAttached(ROLL_HINTED, true);
            ServerPlayNetworking.send(p, new GlideHint(true));
        }
        Trip trip = p.getAttached(TRIP);
        if (trip == null) return;
        int cm = (int) Math.round(trip.step(p.getX(), p.getY(), p.getZ()) * 100);
        if (cm > 0) p.awardStat(GLIDE_ONE_CM, cm);
        if (g.caught()) FLIGHT.trigger(p, trip.distance, trip.high);
    }

    /** A folded glider: the flight goes on until the player is down somewhere. */
    private static void land(ServerPlayer p) {
        Trip trip = p.getAttached(TRIP);
        if (trip == null) return;
        boolean lost = !p.isAlive() || p.isSpectator() || p.isPassenger() || p.getAbilities().flying || p.isFallFlying();
        boolean down = p.onGround() || p.isInWater() || p.isInLava() || p.onClimbable();
        if (!lost && !down) return;
        if (!lost && trip.distance > CARD) {
            // the first long flight has nothing to beat
            int before = p.getAttachedOrElse(BEST, 0), now = (int) trip.distance;
            if (now > before) p.setAttached(BEST, now);
            ServerPlayNetworking.send(p, new Landed(now, (int) trip.high, before > 0 && now > before));
        }
        p.removeAttached(TRIP);
    }

    /** High enough that a first roll is no risk. */
    private static boolean room(ServerPlayer p) {
        return p.getY() - p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) > 8;
    }

    /** The first glider a player ever has comes with a word on how to open it. */
    private static void hint(ServerPlayer p) {
        //? if >=1.21 {
        if (p.hasAttached(HINTED) || !p.getInventory().contains(s -> s.is(WingingIt.GLIDER))) return;
        //?} else {
        /*if (p.hasAttached(HINTED) || p.getInventory().countItem(WingingIt.GLIDER) == 0) return;
        *///?}
        p.setAttached(HINTED, true);
        ServerPlayNetworking.send(p, new GlideHint(false));
    }
}
