package io.github.profetgit.wingingit.selftest;

import io.github.profetgit.wingingit.client.Wake;
import io.github.profetgit.wingingit.client.LandingCard;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.WindLines;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.wind.Sky;
import io.github.profetgit.wingingit.wind.Wind;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class Scenarios {
    private Scenarios() {}

    /** The flat test world's ground, and where a scene's flight started. */
    static int ground;
    private static Vec3 start = Vec3.ZERO, land = Vec3.ZERO;
    private static double top, jolt, lastLift, best;
    private static int aloft;

    static Script build() {
        String only = System.getProperty("wingingit.selftest.scene", "all");
        Script s = new Script();
        if (only.contains("mountain")) return PlayWorld.build(s);
        if (only.contains("feel")) return FeelScenes.feel(s, only);
        s.run(mc -> TestCompat.createWorld(mc, "wingingittest-" + System.currentTimeMillis()))
            .until("world to load", 2400, mc -> mc.player != null && mc.level != null && mc.gui.screen() == null)
            .waitTicks(40)
            .run(mc -> ground = mc.player.blockPosition().getY())
            .check("world loaded", mc -> mc.player.isAlive() ? null : "player not alive");
        if (only.equals("all") || only.contains("smoke")) smoke(s);
        if (only.equals("all") || only.contains("rules")) rules(s);
        if (only.equals("all") || only.contains("glide")) glide(s);
        if (only.equals("all") || only.contains("campfire")) campfire(s);
        if (only.equals("all") || only.contains("ridge")) ridge(s);
        AirScenes.build(s, only);
        BodyScenes.build(s, only);
        FeelScenes.build(s, only);
        SurvivalScenes.build(s, only);
        UiScenes.build(s, only);
        PerfScenes.build(s, only);
        return s;
    }

    private static void smoke(Script s) {
        s.check("mod loaded", mc -> FabricLoader.getInstance().isModLoaded("wingingit") ? null : "wingingit not loaded")
            .check("player alive", mc -> mc.player.isAlive() ? null : "player not alive")
            .check("wind known", mc -> ClientSky.known() ? null : "no wind from the server")
            .run(give())
            .waitTicks(20);
        still(s, "smoke");
    }

    // ------------------------------------------------------------------ opening and closing

    private static void rules(Script s) {
        s.run(calm()).run(give());
        // holding jump from the ground never opens it
        s.run(mc -> mc.options.keyJump.setDown(true)).run(mc -> aloft = 0)
            .each(40, mc -> aloft += open(mc) ? 1 : 0)
            .run(mc -> mc.options.keyJump.setDown(false))
            .check("held jump stays shut", mc -> aloft == 0 ? null : "open for " + aloft + " ticks")
            .waitTicks(15);
        // a fresh press at the top of a jump on flat ground: less than two blocks of air
        s.run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(2)
            .check("no opening in a hop", mc -> open(mc) ? "opened over flat ground" : null).waitTicks(15);
        drop(s, 40);
        s.check("opens in the air", mc -> open(mc) ? null : "still folded")
            .waitTicks(20)
            .check("server agrees", mc -> server(mc) ? null : "the server says folded")
            .run(mc -> mc.options.keyShift.setDown(true)).waitTicks(2).run(mc -> mc.options.keyShift.setDown(false)).waitTicks(3)
            .check("a tap of sneak doesn't let go", mc -> open(mc) ? null : "folded")
            .run(mc -> mc.gameMode.dropItem(mc.player, false)).waitTicks(3)
            .check("the drop key doesn't throw the wing away", mc -> open(mc) && server(mc) && Glide.held(mc.player) ? null : "dropped it")
            .run(mc -> mc.options.keyShift.setDown(true)).waitTicks(8).run(mc -> mc.options.keyShift.setDown(false))
            .check("held sneak lets go", mc -> open(mc) ? "still open" : null)
            .waitTicks(8)
            .check("server let go", mc -> server(mc) ? "the server says open" : null)
            .run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(2)
            .check("opens again", mc -> open(mc) ? null : "still folded")
            .run(mc -> mc.player.getInventory().setSelectedSlot(4)).waitTicks(2)
            .check("changing the slot lets go", mc -> open(mc) ? "still open" : null)
            .run(mc -> mc.player.getInventory().setSelectedSlot(0));
        drop(s, 40);
        s.waitTicks(15).run(cmd("tp @p ~ ~2 ~")).waitTicks(5)
            .check("teleport folds", mc -> open(mc) || server(mc) ? "still open" : null);
        s.run(cmd("fill 20 " + "{g} 20 30 {g1} 30 water")).waitTicks(5);
        s.run(cmd("tp @p 25 {g12} 25")).waitTicks(3).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(2)
            .check("opens over water", mc -> open(mc) ? null : "still folded")
            .run(look(0, 90)).until("water", 200, mc -> mc.player.isInWater()).waitTicks(2)
            .check("water folds", mc -> open(mc) ? "still open" : null);
        // a wall at speed: bounce, fold, no hurt
        s.run(cmd("fill 60 {g} -6 62 {g60} 6 stone")).run(heal());
        s.run(cmd("tp @p 20 {g40} 0.5 -90 30")).waitTicks(12).run(tap(true)).waitTicks(2).run(tap(false))
            .until("the wall", 300, mc -> !open(mc)).waitTicks(3)
            .check("wall bounces", mc -> mc.player.getX() < 60 && mc.player.getDeltaMovement().x < 0 ? null
                : "x " + mc.player.getX() + " going " + mc.player.getDeltaMovement().x)
            .check("wall doesn't hurt", unhurt())
            .run(cmd("fill 60 {g} -6 62 {g60} 6 air")).run(heal()).waitTicks(60).run(heal());
        // opened late in a long fall it saves what it still can
        late(s, 12, 0);
        late(s, 8, 4);
        late(s, 5, 14);
    }

    /** Falls 50 blocks, opens {@code up} above the ground, and may lose at most {@code most} health. */
    private static void late(Script s, int up, float most) {
        s.run(heal()).waitTicks(10).run(cmd("tp @p 0.5 {g52} 0.5 0 0")).waitTicks(8).until("falling", 200, mc -> mc.player.getY() - ground < up + 3)
            .run(tap(true)).waitTicks(2).run(tap(false)).until("down", 400, mc -> mc.player.onGround()).waitTicks(5)
            .run(mc -> WingingItClient.LOG.info("[selftest] opened {} up after a long fall: {} health left", up, mc.player.getHealth()))
            .check("opened " + up + " up it saves you", mc -> mc.player.getHealth() >= 20 - most ? null : "health " + mc.player.getHealth())
            .run(heal()).waitTicks(5);
    }

    // ------------------------------------------------------------------ 60 blocks up, no lift

    private static void glide(Script s) {
        s.run(calm()).run(give());
        launch(s);
        s.check("opens off the edge", mc -> open(mc) ? null : "still folded").run(cmd("tick rate 60"));
        land(s);
        s.check("glide covers 430 to 530 blocks", mc -> {
                double d = land.subtract(start).horizontalDistance();
                return d >= 430 && d <= 530 ? null : "covered " + d;
            })
            .run(mc -> WingingItClient.LOG.info("[selftest] glide covered {} blocks, down at {} on ground {}", land.subtract(start).horizontalDistance(), mc.player.position(),
                mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, mc.player.getBlockX(), mc.player.getBlockZ())))
            .check("landing doesn't hurt", unhurt());
        // the same edge again, for the looks
        launch(s);
        s.waitTicks(40);
        still(s, "first_person");
        s.run(camera(CameraType.THIRD_PERSON_BACK)).waitTicks(5);
        still(s, "behind");
        s.run(look(70, 0)).waitTicks(12);
        still(s, "bank");
        s.run(look(0, 0)).run(camera(CameraType.THIRD_PERSON_FRONT)).waitTicks(30);
        still(s, "front");
        s.run(look(0, 35)).run(camera(CameraType.FIRST_PERSON)).waitTicks(20);
        still(s, "dive");
        s.run(cmd("tick rate 60"));
        land(s);
        s.check("landing from a dive doesn't hurt", unhurt());
    }

    private static void launch(Script s) {
        s.run(heal()).run(cmd("setblock 0 {g59} 0 glass")).run(cmd("tp @p 0.5 {g60} 0.5 0 0")).waitTicks(20)
            .run(mc -> start = mc.player.position())
            .run(mc -> mc.options.keyUp.setDown(true))
            .until("the edge", 60, mc -> mc.player.getZ() > 1.4 && !mc.player.onGround()).waitTicks(2)
            .run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> mc.options.keyUp.setDown(false));
    }

    private static void land(Script s) {
        s.until("landing", 2400, mc -> {
            if (open(mc)) land = mc.player.position();
            trace(mc);
            return !open(mc);
        }).run(cmd("tick rate 20")).waitTicks(10);
    }

    // ------------------------------------------------------------------ flat ground, a campfire

    private static void campfire(Script s) {
        s.run(calm()).run(give()).run(heal())
            .run(cmd("tp @p 200.5 {g} 200.5 0 0")).waitTicks(30)
            .run(cmd("setblock 200 {g} 203 campfire")).run(cmd("tp @p 200.5 {g} 195.5 0 -18")).waitTicks(140);
        still(s, "campfire");
        clip(s, "campfire_clip");
        s.run(cmd("time set midnight")).waitTicks(80);
        still(s, "campfire_night");
        s.run(cmd("time set 1000")).run(cmd("tp @p 200.5 {g} 200.9 0 5")).waitTicks(30);
        s.run(mc -> mc.options.keyUp.setDown(true)).waitTicks(2).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(4)
            .run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> mc.options.keyUp.setDown(false))
            .check("opens over the fire", mc -> open(mc) ? null : "still folded")
            .run(mc -> {
                top = 0;
                aloft = 0;
            })
            .each(400, mc -> {
                if (!open(mc)) return;
                aloft++;
                top = Math.max(top, mc.player.getY() - ground);
                circle(mc, 200.5, 203.5, 3.6);
                trace(mc);
            })
            .check("campfire lifts off flat ground", mc -> top >= 8 ? null : "rose " + top + " in " + aloft + " ticks")
            .run(mc -> WingingItClient.LOG.info("[selftest] campfire top {} aloft {}", top, aloft));
        still(s, "over_fire");
        s.run(look(90, 0)).run(cmd("tick rate 60")).until("landing", 1500, mc -> !open(mc)).run(cmd("tick rate 20")).waitTicks(5)
            .check("campfire landing doesn't hurt", unhurt());
    }

    // ------------------------------------------------------------------ a cliff in the wind

    private static void ridge(Script s) {
        s.run(mc -> Sky.force = new Wind.Now(1, 0, 6)).run(give()).run(heal())
            .run(cmd("tp @p 400.5 {g} 0.5")).waitTicks(60);
        for (int y = 0; y < 60; y += 10) {
            for (int z = -90; z < 90; z += 60)
                s.run(cmd("fill 420 {g" + y + "} " + z + " 440 {g" + (y + 9) + "} " + (z + 59) + " stone")).waitTicks(2);
        }
        s.run(cmd("fill 411 {g14} -1 413 {g14} 1 glass")).run(cmd("tp @p 385.5 {g} 0.5 -90 -20")).waitTicks(140);
        still(s, "ridge_from_below");
        s.run(cmd("tp @p 412.5 {g15} 0.5 -20 10")).waitTicks(120);
        still(s, "ridge_ledge");
        clip(s, "ridge_ledge_clip");
        s.check("lines climb at the cliff", mc -> {
            double v = WindLines.slope(new Vec3(412, ground + 25, 0), 45);
            return v > 0.25 ? null : "mean slope " + v + " of " + WindLines.count();
        });
        s.run(mc -> {
                start = mc.player.position();
                top = jolt = lastLift = 0;
                aloft = 0;
                best = 1;
                mc.options.keyUp.setDown(true);
                mc.player.setYRot(0);
            })
            .until("the edge", 60, mc -> !mc.player.onGround()).waitTicks(2)
            .run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> mc.options.keyUp.setDown(false))
            .check("opens off the ledge", mc -> open(mc) ? null : "still folded");
        s.each(160, Scenarios::soar);
        still(s, "ridge_flying");
        s.run(mc -> SelfTest.startCapture("ridge_inside", 120)).each(50, Scenarios::soar);
        s.run(camera(CameraType.THIRD_PERSON_BACK)).each(20, Scenarios::soar);
        still(s, "ridge_flying_3p");
        s.run(camera(CameraType.FIRST_PERSON)).run(cmd("tick rate 60")).each(1600, Scenarios::soar).run(cmd("tick rate 20"))
            .check("ridge climbs 40 blocks", mc -> top >= 40 ? null : "rose " + top)
            .check("lift changes gently", mc -> jolt <= 0.3 ? null : "changed " + jolt + " in a tick")
            .check("still flying", mc -> open(mc) && server(mc) ? null : "folded after " + aloft + " ticks")
            .run(mc -> WingingItClient.LOG.info("[selftest] ridge rose {} jolt {}", top, jolt));
        still(s, "ridge_top");
        s.run(mc -> Sky.force = null).run(cmd("tp @p 0.5 {g} 0.5"));
    }

    /** Back and forth along the cliff's windy side, turning away from it at each end. */
    static void soar(Minecraft mc) {
        if (!open(mc)) return;
        aloft++;
        Player p = mc.player;
        if (p.getZ() > 50) best = -1;
        if (p.getZ() < -50) best = 1;
        double dx = Math.clamp((410 - p.getX()) * 0.8 - 1.5, -6, 6);
        aim(p, Math.toDegrees(Math.atan2(-dx, best * 10)), -4);
        top = Math.max(top, p.getY() - start.y);
        GlidePhysics f = Glide.of(p).flight;
        if (f.caught() && aloft > 15) jolt = Math.max(jolt, Math.abs(f.lift - lastLift));
        lastLift = f.lift;
    }

    /** Round a point, slowly. */
    static void circle(Minecraft mc, double cx, double cz, double radius) {
        Player p = mc.player;
        double dx = p.getX() - cx, dz = p.getZ() - cz, r = Math.max(0.1, Math.hypot(dx, dz));
        double in = Math.clamp((r - radius) * 0.5, -1, 1.2);
        double tx = -dz / r - dx / r * in, tz = dx / r - dz / r * in;
        aim(p, Math.toDegrees(Math.atan2(-tx, tz)) + 25, -28);
    }

    /** Turns the head there the way a hand on the mouse would. */
    static void aim(Player p, double yaw, double pitch) {
        p.setYRot(p.getYRot() + (float) Math.clamp(GlidePhysics.wrap(yaw - p.getYRot()), -9, 9));
        p.setXRot((float) pitch);
    }

    // ------------------------------------------------------------------ a dedicated server, two players

    static Script multiplayer(String mode) {
        Script s = new Script();
        if (mode.equals("mp-leaver") || mode.equals("mp-back")) return SurvivalScenes.rejoin(mode);
        if (mode.equals("mp-flyer")) return flyer(s);
        if (mode.equals("mp-eyes")) return eyes(s);
        if (mode.equals("mp-pilot")) {
            s.until("wind", 200, mc -> ClientSky.known())
                .until("glider in hand", 1200, mc -> Glide.held(mc.player) && mc.player.onGround() && mc.player.getX() > 8)
                .waitTicks(60)
                .run(look(0, 0)).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false))
                .check("opens over the fire", mc -> open(mc) ? null : "still folded")
                .run(mc -> {
                    ground = (int) mc.player.getY();
                    WingingItClient.LOG.info("WI-MP pilot aloft");
                    aloft = 0;
                })
                .each(2200, mc -> {
                    if (!open(mc)) return;
                    if (++aloft == 1200) {
                        top = mc.player.getY() - ground;
                        WingingItClient.LOG.info("WI-MP pilot minute at {}", String.format(Locale.ROOT, "%.1f", top));
                    }
                    circle(mc, 8.5, 8.5, 3.6);
                })
                .check("flew 60 s climbing", mc -> aloft >= 1200 && top > 40 ? null : "aloft " + aloft + " ticks, up " + top)
                .check("still flying", mc -> open(mc) ? null : "folded after " + aloft)
                .run(mc -> mc.options.keyShift.setDown(true)).waitTicks(8).run(mc -> mc.options.keyShift.setDown(false)).waitTicks(60);
        } else {
            s.until("the pilot", 1200, mc -> pilot(mc) != null)
                .waitTicks(30)
                .check("a late joiner sees the glider", mc -> Glide.of(pilot(mc)).open() && GlidePose.of(pilot(mc)).shown() ? null : "folded here")
                .run(mc -> WingingItClient.LOG.info("WI-MP watcher ready"))
                .until("beside the pilot", 400, mc -> pilot(mc) != null && mc.player.distanceTo(pilot(mc)) < 12)
                .each(20, Scenarios::watch);
            still(s, "pilot_seen");
            s.each(15, Scenarios::watch);
            still(s, "pilot_seen_2");
            s.until("the pilot lets go", 2400, mc -> pilot(mc) == null || !Glide.of(pilot(mc)).open())
                .check("sees it fold", mc -> null);
        }
        return s;
    }

    private static float turned;
    private static int flung;

    /** Off a high platform, a barrel roll, down to skim the flat land, and a landing far enough for the card. */
    private static Script flyer(Script s) {
        return s.until("on the platform, watched", 2400, mc -> ClientSky.known() && Glide.held(mc.player) && mc.player.onGround()
                && mc.player.getY() > -20 && mc.level.players().size() > 1)
            .waitTicks(100)
            .run(look(0, 0)).run(mc -> mc.options.keyUp.setDown(true))
            .until("the edge", 100, mc -> !mc.player.onGround()).waitTicks(2)
            .run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> mc.options.keyUp.setDown(false))
            .check("opens off the platform", mc -> open(mc) ? null : "still folded")
            .waitTicks(30).run(tap(true)).waitTicks(2).run(tap(false))
            .until("landing", 2400, mc -> {
                if (open(mc)) aim(mc.player, 0, mc.player.getY() > -54 ? 30 : 2);
                trace(mc);
                return !open(mc);
            })
            .until("the card", 40, mc -> LandingCard.showing() > 0)
            .check("the card tells the flight", mc -> LandingCard.text().isBlank() ? "empty" : null)
            .run(mc -> WingingItClient.LOG.info("WI-MP flyer card {}", LandingCard.text()))
            .waitTicks(100);
    }

    /** Flies alongside as a spectator and notes what it is shown of the other flyer. */
    private static Script eyes(Script s) {
        return s.until("the flyer", 2400, mc -> pilot(mc) != null)
            .run(mc -> {
                turned = 0;
                flung = 0;
            })
            .until("the flight", 2400, mc -> {
                beside(mc);
                return pilot(mc) != null && Glide.of(pilot(mc)).open();
            })
            .until("the flyer is down", 2400, mc -> {
                beside(mc);
                Player p = pilot(mc);
                if (p == null) return true;
                turned = Math.max(turned, Math.abs(GlidePose.of(p).at(1).spin()));
                flung = Math.max(flung, Wake.drawn());
                return !Glide.of(p).open();
            })
            .check("sees the barrel roll", mc -> turned > 180 ? null : "turned " + turned)
            .check("sees what the pass stirs up", mc -> flung > 5 ? null : "pictures " + flung)
            .run(mc -> WingingItClient.LOG.info("WI-MP eyes roll {} pictures {}", turned, flung));
    }

    private static void beside(Minecraft mc) {
        Player p = pilot(mc);
        if (p == null) return;
        mc.player.setPos(p.getX() + 9, p.getY() + 3, p.getZ());
        watch(mc);
    }

    private static Player pilot(Minecraft mc) {
        for (Player p : mc.level.players()) if (p.getPlainTextName().equals("Pilot")) return p;
        return null;
    }

    private static void watch(Minecraft mc) {
        Player p = pilot(mc);
        if (p == null) return;
        Vec3 d = p.position().add(0, 1.6, 0).subtract(mc.player.getEyePosition());
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }

    // ------------------------------------------------------------------ helpers

    /** One line a second while flying, for reading a flight back from the log. */
    static void trace(Minecraft mc) {
        GlidePhysics f = Glide.of(mc.player).flight;
        if (!open(mc) || f == null || mc.player.tickCount % 10 != 0) return;
        WingingItClient.LOG.info("[selftest] fly t {} at {} speed {} path {} lift {} yaw {} heading {}", String.format(Locale.ROOT, "%.2f", f.time),
            mc.player.position(), (float) f.speed, (float) f.path, (float) f.lift, mc.player.getYRot(), (float) f.heading);
    }

    static boolean open(Minecraft mc) {
        return Glide.of(mc.player).open();
    }

    static boolean server(Minecraft mc) {
        var p = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
        return p != null && Glide.of(p).open();
    }

    /** Up in the air, then opens. */
    static void drop(Script s, int up) {
        s.run(cmd("tp @p 0.5 {g" + up + "} 0.5 0 0")).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(2);
    }

    static Consumer<Minecraft> tap(boolean down) {
        return mc -> mc.options.keyJump.setDown(down);
    }

    static Consumer<Minecraft> look(float yaw, float pitch) {
        return mc -> {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
        };
    }

    static Consumer<Minecraft> camera(CameraType type) {
        return mc -> mc.options.setCameraType(type);
    }

    static Consumer<Minecraft> calm() {
        return mc -> Sky.force = Wind.Now.CALM;
    }

    static Consumer<Minecraft> give() {
        return cmd("item replace entity @p hotbar.0 with " + WingingIt.ID + ":glider").andThen(mc -> mc.player.getInventory().setSelectedSlot(0));
    }

    static Consumer<Minecraft> heal() {
        return cmd("effect give @p instant_health 1 10");
    }

    static java.util.function.Function<Minecraft, String> unhurt() {
        return mc -> mc.player.getHealth() >= mc.player.getMaxHealth() ? null : "health " + mc.player.getHealth();
    }

    /** A server command; {g} and {g12} are the flat world's ground and 12 above it. */
    static Consumer<Minecraft> cmd(String line) {
        return mc -> {
            var server = mc.getSingleplayerServer();
            var m = java.util.regex.Pattern.compile("\\{g(-?\\d*)}").matcher(line);
            String text = m.replaceAll(r -> String.valueOf(ground + (r.group(1).isEmpty() ? 0 : Integer.parseInt(r.group(1)))));
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), text));
        };
    }

    /** A few seconds of motion. */
    static void clip(Script s, String name) {
        s.capture(name, 90).until(name + " frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
    }

    static void still(Script s, String name) {
        s.capture(name, 1).until(name + " frame", 200, mc -> !SelfTest.capturing()).waitTicks(2);
    }
}
