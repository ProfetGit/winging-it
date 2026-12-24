package io.github.profetgit.wingingit.selftest;

import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.client.WindLines;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.wind.Sky;
import io.github.profetgit.wingingit.wind.Thermals;
import io.github.profetgit.wingingit.wind.Wind;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The full wind: warm air, lava, gusts, weather, the Nether and the End. */
final class AirScenes {
    /** One flight: the highest and lowest it got, the biggest change of felt lift in a tick, what the lift cost. */
    private static double top, jolt, lastLift, heading;
    private static int aloft, worked;
    private static long nanos, slowest, lastTime, readSoFar, busiest;
    private static double gust, gustStep, lastGust, blown;

    private AirScenes() {}

    static void build(Script s, String only) {
        List<String> scenes = List.of(only.split(","));
        boolean all = only.equals("all");
        if (all || scenes.contains("air")) air(s);
        if (all || scenes.contains("far")) far(s);
        if (all || scenes.contains("nether")) nether(s);
        if (all || scenes.contains("end")) end(s);
    }

    // ------------------------------------------------------------------ warm air, lava, magma, a storm

    private static void air(Script s) {
        day(s);
        // the test world is one desert: left to itself it has columns of its own
        s.run(mc -> Sky.force = null).waitTicks(20)
            .check("warm air over the desert", mc -> ClientSky.of(mc.level).columns(mc.player.getX(), mc.player.getZ(), 200, 64).isEmpty()
                ? "no column within 200 blocks" : null)
            .run(mc -> Sky.force = Wind.Now.CALM);
        go(s, 200.5, 0, 180.5);
        s.run(mc -> column(mc, 200.5, 200.5, 9)).waitTicks(120);
        s.run(Scenarios.look(0, -25)).waitTicks(5);
        Scenarios.still(s, "column_near");
        launch(s, 200.5, 40, 195.5);
        fly(s, "warm air", 1100, mc -> orbit(mc, 200.5, 200.5, 5.5, -10));
        s.check("warm air reaches 96", mc -> within(top - Scenarios.ground, 96));
        Scenarios.still(s, "column_top");

        go(s, 300.5, 0, 270.5);
        s.run(mc -> Sky.forceColumn = null).run(surface(286, 286, 314, 314, "lava")).waitTicks(100).run(Scenarios.look(0, -4)).waitTicks(100);
        // what keeping the lines going reads from the world, standing still
        s.run(mc -> {
            busiest = 0;
            readSoFar = reads(mc);
        }).each(100, mc -> {
            long now = reads(mc);
            busiest = Math.max(busiest, now - readSoFar);
            readSoFar = now;
        }).run(mc -> WingingItClient.LOG.info("[selftest] most ground reads in a tick {}", busiest))
            .check("ground reads stay few", mc -> busiest <= 40 ? null : busiest + " in a tick");
        s.run(mc -> WingingItClient.LOG.info("[selftest] clock {} lake strokes {} of {}", mc.level.getOverworldClockTime() % 24000, WindLines.heat(), WindLines.count()));
        Scenarios.still(s, "lava_lake");
        s.check("strokes over the lake", mc -> WindLines.heat() > 3 ? null : "only " + WindLines.heat());
        launch(s, 300.5, 10, 295.5);
        fly(s, "lava", 700, mc -> orbit(mc, 300.5, 300.5, 5.5, -10));
        s.check("a lava lake reaches 40", mc -> within(top - Scenarios.ground, 40));
        Scenarios.still(s, "over_lava");

        go(s, 400.5, 0, 270.5);
        s.run(surface(394, 294, 406, 306, "magma_block")).waitTicks(80);
        launch(s, 400.5, 4, 296.5);
        fly(s, "magma", 400, mc -> orbit(mc, 400.5, 300.5, 4.5, -10));
        s.check("magma reaches 16", mc -> within(top - Scenarios.ground, 16));

        go(s, 200.5, 0, 180.5);
        s.run(Scenarios.cmd("weather thunder")).run(mc -> {
            Sky.force = new Wind.Now(1, 0, 6);
            column(mc, 200.5, 200.5, 9);
        }).until("the storm", 400, mc -> mc.level.getThunderLevel(1) > 0.99f);
        s.run(mc -> gust = gustStep = lastGust = blown = lastTime = 0).each(340, mc -> {
                Sky sky = ClientSky.of(mc.level);
                double g = sky.gust();
                gust = Math.max(gust, g);
                // per tick of game time: a lagging client skips ticks when the server sets its clock
                long time = mc.level.getGameTime();
                if (lastTime > 0) gustStep = Math.max(gustStep, Math.abs(g - lastGust) / Math.max(1, Math.abs(time - lastTime)));
                lastTime = time;
                lastGust = g;
                blown = Math.max(blown, sky.wind().strength());
            })
            .check("gusts come", mc -> gust > 0.5 ? null : "strongest " + gust)
            .check("gusts ease in", mc -> gustStep <= 0.11 ? null : "jumped " + gustStep)
            .check("storm wind", mc -> blown > 6 * 1.6 && blown <= 6 * 1.6 * 1.36 ? null : "strongest wind " + blown)
            .check("no warm air in a storm", mc -> ClientSky.of(mc.level).warm(200.5, Scenarios.ground + 30, 200.5) == 0 ? null : "still warm")
            .run(Scenarios.look(-60, 5)).waitTicks(30)
            .run(mc -> WingingItClient.LOG.info("[selftest] storm gust {} step {} wind {} lines {}", gust, gustStep, blown, WindLines.count()));
        Scenarios.still(s, "storm");
        s.until("a gust", 600, mc -> ClientSky.of(mc.level).gust() > 0.3);
        Scenarios.clip(s, "storm_clip");
        launch(s, 200.5, 60, 100.5);
        fly(s, "storm", 200, mc -> Scenarios.aim(mc.player, -90, 0));
        s.check("a gust never lifts", mc -> top - Scenarios.ground <= 61 ? null : "rose to " + (top - Scenarios.ground));
        go(s, 0.5, 0, 0.5);
        s.run(Scenarios.cmd("weather clear")).run(mc -> {
            Sky.force = null;
            Sky.forceColumn = null;
        }).waitTicks(120);
    }

    // ------------------------------------------------------------------ a column from far off

    private static void far(Script s) {
        day(s);
        int[] distance = new int[1];
        s.run(mc -> {
            distance[0] = mc.options.renderDistance().get();
            mc.options.renderDistance().set(14);
            Sky.force = new Wind.Now(1, 0, 4);
        });
        for (int d : new int[] {128, 64, 20}) {
            go(s, 600.5, 0, 600.5 - d);
            s.run(mc -> column(mc, 600.5, 600.5, 8)).run(Scenarios.look(0, d == 128 ? -14 : d == 64 ? -26 : -45)).waitTicks(d == 128 ? 500 : 340)
                .check("strokes seen from " + d, mc -> WindLines.warm() >= 4 ? null : "only " + WindLines.warm());
            s.run(mc -> WingingItClient.LOG.info("[selftest] clock {} column strokes {} of {}", mc.level.getOverworldClockTime() % 24000, WindLines.warm(), WindLines.count()));
            Scenarios.still(s, "far_" + d);
            if (d == 64) Scenarios.clip(s, "far_clip");
        }
        s.run(Scenarios.cmd("time set midnight")).waitTicks(60)
            .check("no warm air at night", mc -> WindLines.warm() == 0 ? null : WindLines.warm() + " strokes left")
            .run(mc -> {
                mc.options.renderDistance().set(distance[0]);
                Sky.force = null;
                Sky.forceColumn = null;
            }).run(Scenarios.cmd("time set 6000"));
        go(s, 0.5, 0, 0.5);
    }

    // ------------------------------------------------------------------ the Nether: only heat

    private static void nether(Script s) {
        String in = "execute in minecraft:the_nether run ";
        s.run(Scenarios.give()).run(mc -> Sky.force = new Wind.Now(1, 0, 6))
            .run(Scenarios.cmd("gamemode creative @p")).run(Scenarios.cmd(in + "tp @p 40.5 10 0.5"))
            .until("the Nether", 600, mc -> mc.level.dimension() == Level.NETHER && mc.gui.screen() == null).waitTicks(100)
            .run(Scenarios.cmd(in + "fill -14 3 -14 14 3 14 lava")).waitTicks(20)
            .check("no wind in the Nether", mc -> ClientSky.of(mc.level).wind().strength() == 0 ? null : "blows")
            .run(Scenarios.cmd(in + "tp @p 0.5 4 -22.5 0 8")).waitTicks(160);
        Scenarios.still(s, "nether_lake");
        s.check("strokes over the lake", mc -> WindLines.heat() > 3 ? null : "only " + WindLines.heat())
            .run(Scenarios.cmd(in + "tp @p 0.5 12 -5.5 0 0")).run(Scenarios.cmd("gamemode survival @p")).waitTicks(4);
        jump(s);
        fly(s, "nether", 800, mc -> orbit(mc, 0.5, 0.5, 5.5, -10));
        s.check("lava lifts in the Nether", mc -> within(top - 4, 40));
        Scenarios.still(s, "nether_up");
        s.run(Scenarios.cmd("gamemode creative @p")).run(Scenarios.cmd("execute in minecraft:overworld run tp @p 0.5 {g} 0.5"))
            .until("the overworld", 600, mc -> mc.level.dimension() == Level.OVERWORLD && mc.gui.screen() == null).waitTicks(60)
            .run(Scenarios.cmd("gamemode survival @p")).run(mc -> Sky.force = null);
    }

    // ------------------------------------------------------------------ the End: steady wind, an island's edge

    private static void end(Script s) {
        String in = "execute in minecraft:the_end run ";
        s.run(Scenarios.give()).run(mc -> Sky.force = null)
            .run(Scenarios.cmd("gamemode creative @p")).run(Scenarios.cmd(in + "tp @p 400.5 80 0.5"))
            .until("the End", 600, mc -> mc.level.dimension() == Level.END && mc.gui.screen() == null)
            .run(mc -> {
                mc.player.getAbilities().flying = true;
                mc.player.onUpdateAbilities();
            }).waitTicks(120)
            .run(Scenarios.cmd(in + "fill 370 0 -70 440 3 0 air")).run(Scenarios.cmd(in + "fill 370 0 1 440 3 70 air"));
        for (int y = 40; y < 72; y += 8) s.run(Scenarios.cmd(in + "fill 420 " + y + " -60 450 " + (y + 7) + " 60 end_stone")).waitTicks(3);
        Wind.Now[] first = new Wind.Now[1];
        s.run(Scenarios.cmd(in + "fill 411 55 -1 413 55 1 glass")).waitTicks(40)
            .run(mc -> first[0] = ClientSky.of(mc.level).wind()).waitTicks(200)
            .check("the End's wind holds", mc -> {
                Wind.Now w = ClientSky.of(mc.level).wind();
                return w.strength() == Wind.END && w.x() == first[0].x() && w.z() == first[0].z() ? null : "was " + first[0] + " now " + w;
            })
            .check("no warm air in the End", mc -> ClientSky.of(mc.level).warm(435, 90, 0) == 0 ? null : "warm")
            .run(mc -> Sky.force = new Wind.Now(1, 0, Wind.END))
            .run(Scenarios.cmd(in + "tp @p 412.5 56 0.5 -20 0")).run(Scenarios.cmd("gamemode survival @p")).waitTicks(100);
        Scenarios.still(s, "end_edge");
        s.run(mc -> mc.options.keyUp.setDown(true))
            .until("off the ledge", 60, mc -> !mc.player.onGround()).waitTicks(4);
        jump(s);
        s.run(mc -> mc.options.keyUp.setDown(false)).run(mc -> heading = 1);
        fly(s, "end", 900, AirScenes::along);
        s.check("an island's edge lifts", mc -> top >= 56 + 25 ? null : "got to y " + top);
        Scenarios.still(s, "end_up");
        s.run(Scenarios.cmd("gamemode creative @p")).run(Scenarios.cmd("execute in minecraft:overworld run tp @p 0.5 {g} 0.5"))
            .until("the overworld", 600, mc -> mc.level.dimension() == Level.OVERWORLD && mc.gui.screen() == null).waitTicks(60)
            .run(Scenarios.cmd("gamemode survival @p")).run(mc -> Sky.force = null);
    }

    // ------------------------------------------------------------------ helpers

    private static long reads(Minecraft mc) {
        Sky sky = ClientSky.of(mc.level);
        return sky.reads + sky.heat.reads;
    }

    private static void day(Script s) {
        s.run(Scenarios.cmd("time set 6000")).run(Scenarios.cmd("weather clear")).run(Scenarios.give()).run(Scenarios.heal());
    }

    /** To another place without a fall: the glider is let go in creative, on the flat world's ground plus {@code up}. */
    private static void go(Script s, double x, int up, double z) {
        s.run(Scenarios.cmd("gamemode creative @p")).waitTicks(2)
            .run(mc -> Scenarios.cmd("tp @p " + x + " " + (Scenarios.ground + up) + " " + z).accept(mc)).waitTicks(60)
            .run(Scenarios.cmd("gamemode survival @p")).run(Scenarios.heal()).waitTicks(5);
    }

    /** Up in the air over a place, and open. */
    private static void launch(Script s, double x, int up, double z) {
        s.run(mc -> Scenarios.cmd("tp @p " + x + " " + (Scenarios.ground + up) + " " + z + " -90 0").accept(mc)).waitTicks(4);
        jump(s);
    }

    private static void jump(Script s) {
        s.run(Scenarios.tap(true)).waitTicks(2).run(Scenarios.tap(false)).waitTicks(2)
            .check("opens", mc -> Scenarios.open(mc) ? null : "still folded at " + mc.player.position());
    }

    private static void fly(Script s, String name, int ticks, Consumer<Minecraft> pilot) {
        s.run(mc -> {
                top = -1000;
                jolt = lastLift = 0;
                aloft = worked = 0;
                nanos = slowest = 0;
            })
            .each(ticks, mc -> {
                if (!Scenarios.open(mc)) return;
                pilot.accept(mc);
                Player p = mc.player;
                aloft++;
                if (aloft == 260 && ticks >= 700) SelfTest.startCapture(name.replace(' ', '_') + "_inside", 120);
                top = Math.max(top, p.getY());
                GlidePhysics f = Glide.of(p).flight;
                if (f.caught() && aloft > 15) jolt = Math.max(jolt, Math.abs(f.lift - lastLift));
                lastLift = f.lift;
                Sky sky = ClientSky.of(mc.level);
                var fires = Glide.of(p).fires.near(mc.level, p.getX(), p.getZ(), Glide.FIRE_RANGE);
                long at = System.nanoTime();
                sky.lift(p.getX(), p.getY(), p.getZ(), fires);
                long took = System.nanoTime() - at;
                nanos += took;
                slowest = Math.max(slowest, took);
                worked++;
                Scenarios.trace(mc);
            })
            .check(name + ": lift changes gently", mc -> jolt <= 0.3 ? null : "changed " + jolt + " in a tick")
            .check(name + ": still flying", mc -> Scenarios.open(mc) && Scenarios.server(mc) ? null : "folded after " + aloft + " ticks")
            .check(name + ": lift is cheap", mc -> nanos / Math.max(1, worked) <= 50_000 ? null : "mean " + nanos / Math.max(1, worked) / 1e6 + " ms")
            .run(mc -> WingingItClient.LOG.info("[selftest] {} top y {} (ground {}) jolt {} lift mean {} ms, worst {} ms", name,
                String.format(Locale.ROOT, "%.1f", top), Scenarios.ground, jolt,
                String.format(Locale.ROOT, "%.4f", nanos / 1e6 / Math.max(1, worked)), String.format(Locale.ROOT, "%.3f", slowest / 1e6)));
    }

    private static String within(double got, double listed) {
        return got >= listed * 0.85 && got <= listed * 1.15 ? null : "got " + got + " up, listed " + listed;
    }

    /** A column that stands for the whole test. */
    private static void column(Minecraft mc, double x, double z, double radius) {
        Sky.forceColumn = new Thermals.Column(x, z, radius, Scenarios.ground, -1_000_000_000L, 1_000_000_000_000L);
    }

    /** Lays a block over the flat ground's top layer. */
    private static Consumer<Minecraft> surface(int x0, int z0, int x1, int z1, String block) {
        return mc -> Scenarios.cmd("fill " + x0 + " " + (Scenarios.ground - 1) + " " + z0 + " " + x1 + " " + (Scenarios.ground - 1) + " " + z1 + " " + block).accept(mc);
    }

    /** Round a point, at the speed the pitch asks for. */
    private static void orbit(Minecraft mc, double cx, double cz, double radius, double pitch) {
        Player p = mc.player;
        double dx = p.getX() - cx, dz = p.getZ() - cz, r = Math.max(0.1, Math.hypot(dx, dz));
        double in = Math.clamp((r - radius) * 0.5, -1, 1.2);
        double tx = -dz / r - dx / r * in, tz = dx / r - dz / r * in;
        Scenarios.aim(p, Math.toDegrees(Math.atan2(-tx, tz)) + 25, pitch);
    }

    /** Back and forth along the island's windy side. */
    private static void along(Minecraft mc) {
        Player p = mc.player;
        if (p.getZ() > 45) heading = -1;
        if (p.getZ() < -45) heading = 1;
        double dx = Math.clamp((410 - p.getX()) * 0.8 - 1.5, -6, 6);
        Scenarios.aim(p, Math.toDegrees(Math.atan2(-dx, heading * 10)), -4);
    }
}
