package io.github.profetgit.wingingit.selftest;

import static io.github.profetgit.wingingit.selftest.Scenarios.aim;
import static io.github.profetgit.wingingit.selftest.Scenarios.camera;
import static io.github.profetgit.wingingit.selftest.Scenarios.cmd;
import static io.github.profetgit.wingingit.selftest.Scenarios.give;
import static io.github.profetgit.wingingit.selftest.Scenarios.ground;
import static io.github.profetgit.wingingit.selftest.Scenarios.heal;
import static io.github.profetgit.wingingit.selftest.Scenarios.look;
import static io.github.profetgit.wingingit.selftest.Scenarios.open;
import static io.github.profetgit.wingingit.selftest.Scenarios.server;
import static io.github.profetgit.wingingit.selftest.Scenarios.still;
import static io.github.profetgit.wingingit.selftest.Scenarios.tap;
import static io.github.profetgit.wingingit.selftest.Scenarios.unhurt;

import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.WingingItClient;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What makes it fun: skimming land ({@code low}) and water ({@code lake}), skips ({@code touch}), braking ({@code brake}),
 * barrel rolls ({@code roll}), what flies up from each ground ({@code ground}) and from a touch on water ({@code splash}), and a free flight down a mountain on film ({@code feeleyes}, {@code feelbehind}). Each
 * stands alone, so they run side by side.
 */
final class FeelScenes {
    private static double low, far, x, spun, slowest;
    private static int t, wet, over, touched;
    private static Vec3 from = Vec3.ZERO;
    private static float down;

    private record Part(String name, Consumer<Script> scene) {}

    private FeelScenes() {}

    static void build(Script s, String only) {
        List<Part> parts = List.of(new Part("low", FeelScenes::low), new Part("lake", FeelScenes::lake), new Part("touch", FeelScenes::touch),
            new Part("brake", FeelScenes::brake), new Part("roll", FeelScenes::roll), new Part("carve", FeelScenes::carve),
            new Part("ground", FeelScenes::ground), new Part("splash", FeelScenes::splash));
        for (Part part : parts) {
            if (!only.equals("all") && !only.contains(part.name)) continue;
            s.run(give()).run(heal()).run(cmd("gamerule send_command_feedback false")).run(mc -> mc.options.renderDistance().set(12));
            s.run(mc -> mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN));
            // the user's own field of view
            s.run(mc -> mc.options.fov().set(80));
            part.scene.accept(s);
            // down and folded before the next one, or its jump comes too soon to open
            s.run(look(0, 0)).run(cmd("tp @p 0.5 {g} 0.5")).waitTicks(40);
        }
    }

    private static void log(Minecraft mc, String what) {
        GlidePhysics f = Glide.of(mc.player).flight;
        if (f == null || mc.player.tickCount % 4 != 0) return;
        Vec3 p = mc.player.position();
        WingingItClient.LOG.info(String.format(Locale.ROOT, "[selftest] %s at %.1f %.2f %.1f speed %.1f path %.0f skim %.2f lift %.1f load %.2f bank %.0f", what,
            p.x, p.y - ground, p.z, f.speed, Math.toDegrees(f.path), f.skim, f.lift, f.load(), f.bank(new GlidePhysics.Tuning())));
    }

    /** Opens 40 up, dives, and levels out low over the ground. */
    private static void dive(Script s, double x, int up) {
        s.run(mc -> io.github.profetgit.wingingit.client.LocalGlide.close(mc.player)).run(heal()).waitTicks(8)
            .run(cmd("tp @p " + x + " {g" + up + "} 0.5 0 0")).until("up there", 200, mc -> mc.player.getY() - ground > up - 8).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(12).run(look(0, 45))
            .until("low", 200, mc -> {
                log(mc, "dive");
                return mc.player.getY() - ground < 9;
            }).run(look(0, 10)).run(mc -> {
                low = 100;
                slowest = 100;
                wet = 0;
                over = 0;
                from = mc.player.position();
            });
    }

    private static void probe(Minecraft mc) {
        log(mc, "skim");
        low = Math.min(low, mc.player.getY() - ground);
        if (mc.player.isInWater()) wet++;
        if (mc.level.getFluidState(BlockPos.containing(mc.player.getX(), ground - 0.5, mc.player.getZ())).is(FluidTags.WATER)) over++;
        if (open(mc)) far = mc.player.getZ() - from.z;
        GlidePhysics f = Glide.of(mc.player).flight;
        if (f != null) slowest = Math.min(slowest, f.speed);
    }

    private static void low(Script s) {
        // a long way over flat ground with steps in it
        for (int[] step : new int[][] {{70, 1}, {90, 2}, {110, 3}, {130, 1}, {131, 2}, {132, 3}})
            s.run(cmd("fill 296 {g} " + step[0] + " 304 {g" + (step[1] - 1) + "} " + (step[0] + 2) + " stone"));
        dive(s, 300.5, 40);
        s.each(150, FeelScenes::probe)
            .check("skims on over steps", mc -> open(mc) && server(mc) && far > 110 && low < 2.5 ? null : "open " + open(mc) + " server " + server(mc) + " after " + far + " lowest " + low)
            .run(mc -> WingingItClient.LOG.info("[selftest] skim over land: {} blocks in 150 ticks, lowest {}, slowest {}", far, low, slowest));
        s.run(mc -> SelfTest.startCapture("land_eyes", 30)).until("frames", 1200, mc -> !SelfTest.capturing());
        s.run(camera(CameraType.THIRD_PERSON_BACK)).run(mc -> SelfTest.startCapture("land_clip", 40)).until("frames", 1200, mc -> !SelfTest.capturing());
        s.until("landing", 600, mc -> {
            log(mc, "land");
            return !open(mc);
        }).check("lands by itself in the end", mc -> null).waitTicks(5).check("landing doesn't hurt", unhurt());
    }

    private static void lake(Script s) {
        s.run(cmd("tp @p 400.5 {g} 0.5 0 0")).run(cmd("forceload add 380 40 420 259")).waitTicks(60);
        for (int z = 40; z < 240; z += 20) s.run(cmd("fill 380 {g-2} " + z + " 420 {g-1} " + (z + 19) + " water")).waitTicks(4);
        dive(s, 400.5, 40);
        s.run(look(0, 14)).each(46, FeelScenes::probe).run(mc -> SelfTest.startCapture("water_eyes", 60)).each(22, FeelScenes::probe)
            .until("frames", 1200, mc -> !SelfTest.capturing()).run(camera(CameraType.THIRD_PERSON_BACK));
        s.run(bare(true)).run(mc -> SelfTest.startCapture("water_clip", 90)).each(34, FeelScenes::probe).until("frames", 1200, mc -> !SelfTest.capturing())
            .check("skims over water dry", mc -> open(mc) && wet == 0 && far > 80 && over > 60 ? null : "open " + open(mc) + " wet " + wet + " after " + far + " over water " + over)
            .run(bare(false)).run(mc -> WingingItClient.LOG.info("[selftest] skim over water: {} blocks, lowest {}", far, low));
    }

    /** Pulled out of a steep dive a moment too late, from three heights: it brushes the ground and skips off. */
    private static void touch(Script s) {
        s.run(mc -> touched = 0);
        for (double pull : new double[] {5, 6, 7}) {
            s.run(mc -> io.github.profetgit.wingingit.client.LocalGlide.close(mc.player)).run(heal()).waitTicks(8)
                .run(cmd("tp @p 500.5 {g40} 0.5 0 0")).waitTicks(5).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(12).run(look(0, 65))
                .until("ground near", 200, mc -> mc.player.getY() - ground < pull).run(look(0, 20)).run(mc -> {
                    low = 100;
                    slowest = 100;
                    from = mc.player.position();
                }).each(30, FeelScenes::probe).run(mc -> {
                    WingingItClient.LOG.info("[selftest] pulled out at {}: lowest {} speed {} flying {}", pull, low, slowest, open(mc) && server(mc));
                    if (low < 0.15 && open(mc) && server(mc)) touched++;
                });
        }
        s.check("a touch in passing isn't a landing", mc -> touched > 0 ? null : "never touched and flew on");
    }

    /** The bars and the hotbar cover just what a low pass stirs up. */
    private static Consumer<Minecraft> bare(boolean on) {
        return mc -> {
            if (mc.gui.hud.isHidden() != on) mc.gui.hud.toggle();
        };
    }

    private static void films(Script s) {
        s.until("frames", 2400, mc -> !SelfTest.capturing());
    }

    /** Low over grass, dirt, snow, stone, sand and leaves, from behind and from your own eyes. */
    private static void ground(Script s) {
        String[] kinds = {"grass_block", "dirt", "snow_block", "stone", "red_sand", "oak_leaves[persistent=true]"};
        s.run(cmd("tp @p 800.5 {g} 0.5 0 0")).run(cmd("forceload add 788 0 812 270")).waitTicks(60);
        for (int i = 0; i < 6; i++) s.run(cmd("fill 788 {g-1} " + (84 + i * 28) + " 812 {g-1} " + (111 + i * 28) + " " + kinds[i])).waitTicks(4);
        for (boolean eyes : new boolean[] {false, true}) {
            dive(s, 800.5, 40);
            s.run(look(0, eyes ? 16 : 12)).run(bare(!eyes)).run(camera(eyes ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK)).waitTicks(6)
                .run(mc -> SelfTest.startCapture(eyes ? "ground_eyes" : "ground_behind", 480));
            films(s);
            s.check(eyes ? "flew it in your own eyes" : "flew it from behind", mc -> open(mc) ? null : "folded");
        }
    }

    /** Out of a dive onto a lake: it touches the water and skips off. */
    private static void splash(Script s) {
        s.run(cmd("tp @p 900.5 {g} 0.5 0 0")).run(cmd("forceload add 885 0 915 160")).waitTicks(60);
        for (int z = 4; z < 150; z += 20) s.run(cmd("fill 885 {g-2} " + z + " 915 {g-1} " + (z + 19) + " water")).waitTicks(4);
        s.run(mc -> touched = 0);
        for (String how : new String[] {"behind", "eyes", "front", "night"}) {
            CameraType view = how.equals("eyes") ? CameraType.FIRST_PERSON : how.equals("front") ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK;
            s.run(mc -> io.github.profetgit.wingingit.client.LocalGlide.close(mc.player)).run(heal()).waitTicks(8).run(bare(!how.equals("eyes"))).run(camera(view));
            if (how.equals("night")) s.run(cmd("time set midnight")).waitTicks(20);
            s.run(cmd("tp @p 900.5 {g40} 0.5 0 0")).until("up there", 200, mc -> mc.player.getY() - ground > 30).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(12).run(look(0, 65))
                .until("water near", 200, mc -> mc.player.getY() - ground < 5.2).run(look(0, 24)).run(mc -> {
                    low = 100;
                    from = mc.player.position();
                    SelfTest.startCapture("splash_" + how, 90);
                }).each(28, FeelScenes::probe).run(mc -> {
                    WingingItClient.LOG.info("[selftest] {}: lowest {}", how, low);
                    if (low < 0.05) touched++;
                });
            films(s);
            s.check("off the water again, " + how, mc -> open(mc) && !mc.player.isInWater() ? null : "open " + open(mc));
        }
        s.check("touched it", mc -> touched > 0 ? null : "never").run(cmd("time set noon"));
    }

    private static void brake(Script s) {
        dive(s, 600.5, 40);
        s.run(mc -> mc.options.keyDown.setDown(true)).until("landing", 200, mc -> {
            probe(mc);
            return !open(mc);
        }).run(mc -> mc.options.keyDown.setDown(false)).check("braking lands within 90 blocks", mc -> far < 90 ? null : "went " + far)
            .run(mc -> WingingItClient.LOG.info("[selftest] braking took {} blocks", far)).waitTicks(5).check("braking landing doesn't hurt", unhurt());
    }

    /** To the right, from behind and from your own eyes, and what the view does in a turn. */
    private static void roll(Script s) {
        s.run(cmd("tp @p 700.5 {g70} 0.5 0 0")).waitTicks(5).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(24).run(camera(CameraType.THIRD_PERSON_BACK)).waitTicks(8)
            .run(mc -> {
                x = mc.player.getX();
                spun = 0;
                down = 0;
                SelfTest.startCapture("roll", 75);
            }).waitTicks(3).run(mc -> mc.options.keyRight.setDown(true)).run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> mc.options.keyRight.setDown(false))
            .each(22, mc -> {
                log(mc, "roll");
                float now = GlidePose.of(mc.player).at(1).spin();
                spun = Math.max(spun, now);
                down = now;
            })
            .check("rolls right round", mc -> spun > 300 && down == 0 ? null : "spun " + spun + " left " + down)
            .check("slips to the side", mc -> x - mc.player.getX() > 2 ? null : "moved " + (x - mc.player.getX()))
            .until("frames", 1200, mc -> !SelfTest.capturing()).check("still flying", mc -> open(mc) && server(mc) ? null : "folded");
        s.run(camera(CameraType.FIRST_PERSON)).waitTicks(10).run(mc -> SelfTest.startCapture("roll_eyes", 75)).run(tap(true)).waitTicks(2).run(tap(false))
            .until("frames", 1200, mc -> !SelfTest.capturing()).each(14, mc -> aim(mc.player, mc.player.getYRot() + 9, 5));
        still(s, "turn_eyes");
    }

    /** Left, right, left on the keys in your own eyes: the wing goes over in one sweep. */
    private static void carve(Script s) {
        s.run(cmd("tp @p 700.5 {g90} 0.5 0 0")).waitTicks(5).run(camera(CameraType.FIRST_PERSON)).run(tap(true)).waitTicks(2).run(tap(false)).run(look(0, 12)).waitTicks(50)
            .run(mc -> {
                low = 100;
                spun = 0;
                t = 0;
                SelfTest.startCapture("carve_eyes", 200);
            });
        for (int i = 0; i < 4; i++) {
            boolean left = i % 2 == 0;
            s.run(mc -> {
                mc.options.keyLeft.setDown(left);
                mc.options.keyRight.setDown(!left);
            }).each(14, mc -> {
                log(mc, "carve");
                GlidePose.Shown now = GlidePose.of(mc.player).at(1);
                // how far the wing drops back between two turns, and how far over it swings
                if (++t == 14) far = now.rise();
                if (t > 14) low = Math.min(low, now.rise());
                spun = Math.max(spun, Math.abs(now.tilt()));
            });
        }
        s.run(mc -> {
            mc.options.keyLeft.setDown(false);
            mc.options.keyRight.setDown(false);
        });
        films(s);
        s.check("the wing stays up between two turns", mc -> low > far - 0.01 ? null : "from " + far + " down to " + low)
            .check("and doesn't swing past", mc -> spun < 18 ? null : "tilted " + spun);
        s.check("flew the turns", mc -> open(mc) && server(mc) ? null : "folded");
    }

    // ------------------------------------------------------------------ a free flight

    /** The play world's mountain: down its windy side, along the valley, up again, round. */
    static Script feel(Script s, String only) {
        s.run(mc -> TestCompat.createNormalWorld(mc, "feel", 445))
            .until("world to load", 4000, mc -> mc.player != null && mc.level != null && mc.gui.screen() == null)
            .run(mc -> mc.options.renderDistance().set(16)).run(mc -> mc.options.bobView().set(false))
            .run(cmd("gamerule send_command_feedback false")).run(cmd("time set 2500")).run(cmd("weather clear")).run(cmd("gamemode spectator @p"))
            .run(cmd("tp @p 130 200 -8242")).waitTicks(600);
        if (!only.contains("behind")) flight(s, "feel_eyes", CameraType.FIRST_PERSON);
        if (!only.contains("eyes")) flight(s, "feel_behind", CameraType.THIRD_PERSON_BACK);
        return s;
    }

    private static final net.minecraft.world.phys.Vec3 EAST = new net.minecraft.world.phys.Vec3(1, 0, 0);

    private static void flight(Script s, String name, CameraType view) {
        s.run(mc -> io.github.profetgit.wingingit.client.LocalGlide.close(mc.player)).run(cmd("gamemode survival @p")).run(give()).run(cmd("tp @p 130.5 185 -8241.5")).waitTicks(3)
            .run(mc -> {
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(EAST.x, -EAST.z)));
                mc.player.setXRot(5);
                mc.player.setDeltaMovement(-EAST.x * 0.3, 0.1, -EAST.z * 0.3);
                t = 0;
            }).run(camera(view)).run(tap(true)).waitTicks(2).run(tap(false)).run(mc -> SelfTest.startCapture(name, 1320));
        s.each(440, FeelScenes::pilot).until("frames", 4000, mc -> !SelfTest.capturing())
            .check(name + " flew on", mc -> t >= 440 || open(mc) ? null : "folded at tick " + t);
    }

    private static float yaw;

    /** Two hands on the mouse: a dive down the slope, level along the land, a swoop, carving left and right, a roll, again. */
    private static void pilot(Minecraft mc) {
        if (t == 0) yaw = mc.player.getYRot();
        t++;
        if (!open(mc)) return;
        log(mc, "feel " + t);
        double up = mc.player.getY() - mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, mc.player.getBlockX(), mc.player.getBlockZ());
        float pitch, turn = 0;
        int k = t % 220;
        if (k < 24) pitch = 4;
        else if (k < 100) pitch = up > 14 ? 40 : up > 6 ? 24 : 10;
        else if (k < 128) pitch = -42;
        else if (k < 150) pitch = -6;
        else {
            pitch = up > 14 ? 24 : 8;
            turn = k < 180 ? 55 : -55;
        }
        mc.player.setYRot(mc.player.getYRot() + Mth.clamp((yaw + turn - mc.player.getYRot()) * 0.16f, -7, 7));
        mc.player.setXRot(mc.player.getXRot() + Mth.clamp((pitch - mc.player.getXRot()) * 0.2f, -6, 6));
        mc.options.keyJump.setDown(k == 140 || k == 141);
    }
}
