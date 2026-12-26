package io.github.profetgit.wingingit.selftest;

import static io.github.profetgit.wingingit.selftest.Scenarios.*;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.wind.Sky;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;

/** What it costs: one flight, the air around it, fifty gliders on screen. Scene {@code perf}, alone on the machine. */
final class PerfScenes {
    private static final List<Pilot> CROWD = new ArrayList<>();
    private static final List<Long> FRAMES = new ArrayList<>();
    private static double folded, open, plain, lined;

    private PerfScenes() {}

    static void build(Script s, String only) {
        if (!only.contains("perf")) return;
        s.run(give()).run(cmd("gamemode spectator @p")).run(cmd("tp @p 0.5 {g80} 0.5 0 0")).run(mc -> mc.options.framerateLimit().set(260)).waitTicks(60);
        s.check("a tick of flight under 0.05 ms", mc -> {
            Sky sky = ClientSky.of(mc.level);
            Glide g = Glide.of(mc.player);
            GlidePhysics f = new GlidePhysics(0, -1, 9, 0);
            double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
            long best = Long.MAX_VALUE;
            for (int round = 0; round < 30; round++) {
                long t = System.nanoTime();
                for (int i = 0; i < 100; i++) {
                    double at = i * 0.5;
                    double lift = sky.lift(x + at, y, z, g.fires.near(mc.level, x + at, z, Glide.FIRE_RANGE));
                    f.step(sky.rules().flight, new GlidePhysics.Input(0, 0, 0, 0, false), new GlidePhysics.Air(lift, 0, 0));
                }
                best = Math.min(best, System.nanoTime() - t);
            }
            double ms = best / 100 / 1e6;
            WingingItClient.LOG.info("[selftest] perf flight tick {} ms", fmt(ms));
            return ms < 0.05 ? null : ms + " ms";
        });
        s.run(mc -> crowd(mc)).waitTicks(30).run(mc -> FRAMES.clear()).each(100, mc -> hold(mc, false)).run(mc -> folded = median())
            .run(mc -> CROWD.forEach(p -> p.open(0, -1, 9))).each(30, mc -> hold(mc, true)).run(mc -> FRAMES.clear()).each(100, mc -> hold(mc, true)).run(mc -> open = median());
        s.capture("crowd", 1).until("frames", 1200, mc -> !SelfTest.capturing());
        s.check("fifty gliders under 1.5 ms a frame", mc -> {
            WingingItClient.LOG.info("[selftest] perf 50 players folded {} ms, gliding {} ms", fmt(folded), fmt(open));
            return open - folded < 1.5 ? null : folded + " then " + open;
        }).run(mc -> CROWD.forEach(p -> mc.level.removeEntity(p.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED)));
        s.run(mc -> Config.get().lines.count = 0).waitTicks(60).run(mc -> FRAMES.clear()).waitTicks(100).run(mc -> plain = median())
            .run(mc -> Config.get().lines.count = 12).waitTicks(120).run(mc -> FRAMES.clear()).waitTicks(100).run(mc -> lined = median())
            .check("wind lines under 0.3 ms a frame", mc -> {
                WingingItClient.LOG.info("[selftest] perf lines off {} ms, on {} ms", fmt(plain), fmt(lined));
                return lined - plain < 0.3 ? null : plain + " then " + lined;
            });
    }

    /** Called once a frame. */
    static void frame() {
        long now = System.nanoTime();
        if (last != 0) FRAMES.add(now - last);
        last = now;
    }

    private static long last;

    private static double median() {
        List<Long> l = new ArrayList<>(FRAMES);
        l.sort(null);
        return l.isEmpty() ? 0 : l.get(l.size() / 2) / 1e6;
    }

    private static void crowd(Minecraft mc) {
        CROWD.clear();
        for (int i = 0; i < 50; i++) {
            Pilot p = Pilot.make(mc, mc.player.getX() - 13.5 + i % 10 * 3, mc.player.getY() - 4 + i / 10 * 3, mc.player.getZ() + 14, 0, i * 330000);
            CROWD.add(p);
        }
    }

    /** Keeps them on the spot, before the camera. */
    private static void hold(Minecraft mc, boolean flying) {
        for (int i = 0; i < CROWD.size(); i++) {
            Pilot p = CROWD.get(i);
            p.setPos(mc.player.getX() - 13.5 + i % 10 * 3, mc.player.getY() - 4 + i / 10 * 3, mc.player.getZ() + 14);
            p.setDeltaMovement(0, 0, 0);
        }
    }

    private static String fmt(double ms) {
        return String.format(Locale.ROOT, "%.4f", ms);
    }
}
