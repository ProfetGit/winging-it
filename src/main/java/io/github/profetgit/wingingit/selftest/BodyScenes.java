package io.github.profetgit.wingingit.selftest;

import java.util.List;
//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
//?}
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
//? if >=1.20.5 {
import net.minecraft.world.level.block.entity.BannerPatternLayers;
//?}
import net.minecraft.world.level.block.entity.BannerPatterns;
import static io.github.profetgit.wingingit.selftest.Scenarios.*;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.GlidePose;
//? if >=26.1 {
import io.github.profetgit.wingingit.client.GliderLayer;
//?}
import io.github.profetgit.wingingit.client.WingingItClient;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.player.AbstractClientPlayer;
//?}
import net.minecraft.util.Mth;

/** How the body, the cloth and the camera move. */
final class BodyScenes {
    private static float low, high, last, biggest, reach;
    private static int calmAt, t, hung;
    private static double fov, from;
    private static float armsOff, bodyOff;

    private BodyScenes() {}

    static void build(Script s, String only) {
        if (only.equals("all") || only.contains("open")) open(s);
        if (only.contains("cloth")) cloth(s);
        if (only.contains("eyes")) eyes(s);
        if (only.contains("longfall")) longfall(s);
    }

    private static void probe(Minecraft mc) {
        GlidePose.Shown p = GlidePose.of(mc.player).at(1);
        t++;
        reach = Math.max(reach, p.flare());
        low = Math.min(low, p.trail());
        high = Math.max(high, p.trail());
        biggest = Math.max(biggest, Math.abs(p.trail() - last));
        // settled: hardly moving any more
        if (p.open() < 1 || Math.abs(p.trail() - last) > 0.8f) calmAt = t;
        last = p.trail();
        if (t % 2 == 0) WingingItClient.LOG.info("[selftest] pose t {} open {} trail {} legs {} nose {} bank {} lean {} fill {} snap {} ripple {} flare {}", t,
            f(p.open()), f(p.trail()), f(p.legs()), f(p.nose()), f(p.bank()), f(p.lean()), f(p.fill()), f(p.snap()), f(p.ripple()), f(p.flare()));
    }

    /** Why a player hangs in the air: is the land there, and where does the server think they are. */
    private static void hanging(Minecraft mc) {
        if (++hung % 40 != 0) return;
        var p = mc.player;
        var s = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        WingingItClient.LOG.info("[selftest] hanging at {} motion {} ground {} flying {} land {} server at {} chunks {} glide {}/{} paused {}", p.position(),
            p.getDeltaMovement(), p.onGround(), p.getAbilities().flying, mc.level.hasChunkAt(p.blockPosition()), s.position(),
            mc.level.getChunkSource().getLoadedChunksCount(), Scenarios.open(mc), io.github.profetgit.wingingit.flight.Glide.of(s).open(), mc.isPaused());
    }

    private static void ready(Minecraft mc) {
        io.github.profetgit.wingingit.client.LocalGlide.close(mc.player);
    }

    private static java.util.function.Consumer<Minecraft> place(double x, int up, double z) {
        return cmd("tp @p " + x + " {g" + up + "} " + z + " 0 0").andThen(mc -> io.github.profetgit.wingingit.flight.Glide.of(mc.player).wait = 0);
    }

    private static String f(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static void reset(Minecraft mc) {
        low = high = biggest = 0;
        last = 4;
        t = calmAt = 0;
    }

    /** Seen from the side: opening, the swing, a turn, a dive, the landing. */
    private static void open(Script s) {
        s.run(give()).run(heal()).run(camera(CameraType.THIRD_PERSON_BACK));
        // the swing depends on how fast the fall is at opening: set it, or a late teleport on a busy machine changes it
        // the world round the start has to be there again, or the player hangs still while the key is pressed
        s.run(cmd("tp @p 0.5 {g} 0.5 0 0")).waitTicks(60);
        // the glide scene leaves its glass step up here
        s.run(cmd("setblock 0 {g59} 0 air"));
        s.run(cmd("tp @p 0.5 {g60} 0.5 0 0")).until("up there", 200, mc -> mc.player.getY() > ground + 50).run(mc -> t = mc.player.tickCount)
            // after a trip from far away the player hangs still until the world is back
            .until("moving again", 600, mc -> {
                hanging(mc);
                return mc.player.tickCount > t + 1 && !mc.player.onGround() && mc.player.getDeltaMovement().y < 0;
            }).run(BodyScenes::reset)
            .run(mc -> mc.player.setDeltaMovement(0, -0.5, 0.28))
            .run(tap(true)).run(mc -> SelfTest.startCapture("opening", 90)).waitTicks(2).run(tap(false))
            .each(46, BodyScenes::probe)
            .check("the body swings through", mc -> low < 0 && high < 60 ? null : "swung from " + low + " to " + high)
            .check("the swing calms within 1.5 s", mc -> calmAt <= 36 ? null : "still swinging at tick " + calmAt)
            .check("no jumps in the swing", mc -> biggest < 13 ? null : "moved " + biggest + " degrees in a tick")
            .until("frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
        // a hard turn to the right
        s.each(12, mc -> aim(mc.player, mc.player.getYRot() + 9, 0)).run(BodyScenes::probe);
        s.run(mc -> SelfTest.startCapture("turning", 60)).each(20, mc -> aim(mc.player, mc.player.getYRot() + 9, 0))
            .check("banks right", mc -> GlidePose.of(mc.player).at(1).bank() > 15 ? null : "bank " + GlidePose.of(mc.player).at(1).bank())
            .until("frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
        // a dive, seen by the pilot: the view opens up a little
        s.run(cmd("tp @p 0.5 {g120} 0.5 0 0")).waitTicks(14).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(20).run(camera(CameraType.FIRST_PERSON))
            .run(mc -> fov = mc.player.getFieldOfViewModifier(true, 1)).run(mc -> mc.options.keyUp.setDown(true)).waitTicks(50)
            .check("a dive widens the view", mc -> {
                double now = mc.player.getFieldOfViewModifier(true, 1);
                return now > fov + 0.03 && now < fov + 0.12 ? null : "view " + fov + " then " + now;
            });
        still(s, "dive_view");
        s.run(camera(CameraType.THIRD_PERSON_BACK)).waitTicks(3);
        still(s, "dive");
        s.run(mc -> mc.options.keyUp.setDown(false)).run(look(0, 0));
        // feet reach for the ground
        s.run(BodyScenes::ready).waitTicks(8).run(place(100.5, 12, 0.5)).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false))
            .until("near the ground", 400, mc -> mc.player.getY() - ground < 2.2).run(mc -> reach = 0).run(mc -> SelfTest.startCapture("landing", 60))
            .until("landing", 200, mc -> {
                probe(mc);
                return !Scenarios.open(mc);
            }).check("feet reach for the ground", mc -> reach > 0.5 ? null : "flare " + reach).until("frames", 1200, mc -> !SelfTest.capturing())
            .waitTicks(14).check("folded and gone", mc -> GlidePose.of(mc.player).shown() ? "still there" : null)
            .check("landing doesn't hurt", unhurt());
        // a wall beside the right tip, a roof
        s.run(cmd("fill 128 {g10} -5 128 {g30} 60 stone")).run(cmd("fill 145 {g24} -5 155 {g24} 60 stone"))
            .run(BodyScenes::ready).waitTicks(8).run(place(129.5, 26, 0.5)).waitTicks(4).run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(16)
            .check("the tip folds at a wall", mc -> GlidePose.of(mc.player).at(1).right() > 0.6 ? null : "right " + GlidePose.of(mc.player).at(1).right());
        still(s, "wall");
        s.run(BodyScenes::ready).waitTicks(8).run(place(150.5, 21, 0.5)).waitTicks(3).run(tap(true)).waitTicks(2).run(tap(false)).each(12, mc -> mc.player.setPos(mc.player.getX(), ground + 21.9, mc.player.getZ()))
            .check("the cloth lies flat under a roof", mc -> GlidePose.of(mc.player).at(1).roof() > 0.5 ? null : "roof " + GlidePose.of(mc.player).at(1).roof());
        still(s, "roof");
        s.run(camera(CameraType.FIRST_PERSON)).run(cmd("tp @p 0.5 {g} 0.5"));
    }

    /** Opened far down a fall, seen from behind: mods with a falling pose of their own have started it by then. */
    private static void longfall(Script s) {
        s.run(give()).run(heal()).run(camera(CameraType.THIRD_PERSON_BACK)).run(cmd("time set 2000")).run(ParCoolSeen::learnAll);
        s.run(cmd("tp @p 0.5 {g} 0.5 0 0"))// a mod's first-run guide would pause the game
            .each(100, mc -> mc.gui.setScreen(null)).run(cmd("tp @p 0.5 {g80} 0.5 0 0")).run(look(0, 10))
            .until("up there", 200, mc -> mc.player.getY() > ground + 70).run(mc -> from = mc.player.getY())
            .until("falling far", 600, mc -> from - mc.player.getY() > 26)
            .run(mc -> SelfTest.startCapture("longfall", 180))
            .run(ParCoolSeen.dive(true)).waitTicks(2).run(ParCoolSeen.dive(false))
            .until("falling farther", 100, mc -> {
                ParCoolSeen.log(mc);
                return from - mc.player.getY() > 36;
            })
            .run(mc -> WingingItClient.LOG.info("[selftest] longfall opens after {} blocks", f((float) (from - mc.player.getY()))))
            .run(tap(true)).waitTicks(2).run(tap(false)).each(10, ParCoolSeen::log)
            .run(mc -> armsOff = bodyOff = 0)
            //? if <26.1 {
            /*.run(OldPose::watch)
            *///?}
            .each(28, BodyScenes::compare)
            .check("opens in a long fall", mc -> Scenarios.open(mc) && GlidePose.of(mc.player).at(1).up() >= 1 ? null : "open " + GlidePose.of(mc.player).at(1).open())
            .check("the arms stay on the bar", mc -> armsOff < 2 ? null : "another mod moved them " + armsOff + " degrees")
            .check("the body and legs stay posed", mc -> bodyOff < 2 ? null : "another mod moved them " + bodyOff + " degrees")
            .run(mc -> WingingItClient.LOG.info("[selftest] longfall pose off by: arms {} body and legs {}", f(armsOff), f(bodyOff)))
            //? if <26.1 {
            /*.check("the player is drawn by the game", mc -> OldPose.frames > 0 ? null : "none of the usual drawings seen")
            .check("the whole body tilts with the wing", mc -> OldPose.tiltOff < 4 ? null : "off by " + OldPose.tiltOff + " degrees, asked " + OldPose.asked)
            .run(mc -> WingingItClient.LOG.info("[selftest] longfall tilt off by {} of {} asked, over {} drawings", f(OldPose.tiltOff), f(OldPose.asked), OldPose.frames))
            .run(OldPose::stop)
            *///?}
            .until("frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
        //? if <26.1 {
        /*// ParCool only dives when falling fast, so the glider has to be diving
        s.run(cmd("tp @p 0.5 {g150} 0.5 0 0")).run(look(0, 10)).run(mc -> from = mc.player.getY()).waitTicks(5)
            .run(mc -> from = mc.player.getY()).until("falling again", 600, mc -> from - mc.player.getY() > 26)
            .run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(10).run(look(0, 70)).waitTicks(30).run(mc -> SelfTest.startCapture("longfall_dive", 60))
            .run(mc -> armsOff = bodyOff = 0).run(OldPose::watch).run(ParCoolSeen.dive(true)).each(3, BodyScenes::compare).run(ParCoolSeen.dive(false))
            .each(25, BodyScenes::compare)
            .check("still on the glider in a steep dive", mc -> Scenarios.open(mc) && armsOff < 2 && bodyOff < 2 && OldPose.tiltOff < 4 ? null
                : "open " + Scenarios.open(mc) + ", off by: arms " + armsOff + " body and legs " + bodyOff + " tilt " + OldPose.tiltOff)
            .run(mc -> WingingItClient.LOG.info("[selftest] longfall dive off by: arms {} body and legs {} tilt {}", f(armsOff), f(bodyOff), f(OldPose.tiltOff)))
            .run(OldPose::stop).until("dive frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
        *///?}
        s.run(BodyScenes::ready).run(camera(CameraType.FIRST_PERSON)).run(cmd("tp @p 0.5 {g} 0.5"));
    }

    /** Sets the player's model up as it is for drawing, every mod's pose included, and holds it against ours alone. */
    private static void compare(Minecraft mc) {
        ParCoolSeen.log(mc);
        //? if <26.1 {
        /*armsOff = OldPose.armsOff;
        bodyOff = OldPose.bodyOff;
        *///?}
        //? if >=26.1 {
        @SuppressWarnings("unchecked")
        var renderer = (AvatarRenderer<AbstractClientPlayer>) (Object) mc.getEntityRenderDispatcher().getRenderer(mc.player);
        AvatarRenderState state = renderer.createRenderState((AbstractClientPlayer) mc.player, 1);
        GlidePose.Shown shown = state.getData(GlidePose.KEY);
        if (shown == null) return;
        PlayerModel model = renderer.getModel();
        model.setupAnim(state);
        ModelPart[] arms = {model.rightArm, model.leftArm}, rest = {model.root(), model.body, model.rightLeg, model.leftLeg};
        float[] armsLeft = angles(arms), restLeft = angles(rest);
        GliderLayer.pose(model, shown, state.xRot, state.yRot);
        armsOff = Math.max(armsOff, apart(armsLeft, angles(arms)));
        bodyOff = Math.max(bodyOff, apart(restLeft, angles(rest)));
        //?}
    }

    //? if >=26.1 {
    private static float[] angles(ModelPart[] parts) {
        float[] a = new float[parts.length * 3];
        for (int i = 0; i < parts.length; i++) {
            a[i * 3] = parts[i].xRot;
            a[i * 3 + 1] = parts[i].yRot;
            a[i * 3 + 2] = parts[i].zRot;
        }
        return a;
    }

    private static float apart(float[] a, float[] b) {
        float most = 0;
        for (int i = 0; i < a.length; i++) most = Math.max(most, Math.abs(Mth.wrapDegrees((a[i] - b[i]) * Mth.RAD_TO_DEG)));
        return most;
    }
    //?}

    /** What the pilot sees: opening, level, turning, diving, and the wing setting turned down. */
    private static void eyes(Script s) {
        s.run(give()).run(heal()).run(cmd("gamerule send_command_feedback false")).run(cmd("time set 2000")).run(camera(CameraType.FIRST_PERSON));
        s.run(cmd("tp @p 0.5 {g90} 0.5 0 0")).waitTicks(4).run(tap(true)).run(mc -> SelfTest.startCapture("eyes_open", 60)).waitTicks(2).run(tap(false))
            .until("frames", 1200, mc -> !SelfTest.capturing()).waitTicks(14);
        still(s, "eyes_level");
        s.each(8, mc -> aim(mc.player, mc.player.getYRot() + 8, 0));
        still(s, "eyes_turn");
        s.each(12, mc -> aim(mc.player, mc.player.getYRot(), 0)).run(look(0, -35)).waitTicks(5);
        still(s, "eyes_up");
        s.run(look(0, 30)).run(mc -> mc.options.keyUp.setDown(true)).waitTicks(25);
        still(s, "eyes_dive");
        s.run(mc -> mc.options.keyUp.setDown(false)).run(look(0, 0)).run(mc -> Config.get().view.wing = 0.5).waitTicks(20);
        still(s, "eyes_half");
        s.run(mc -> Config.get().view.wing = 0).waitTicks(4);
        still(s, "eyes_none");
        s.run(mc -> Config.get().view.wing = 1).run(BodyScenes::ready).run(cmd("tp @p 0.5 {g90} 0.5 0 0")).waitTicks(20).run(mc -> Config.get().view.chase = true)
            .run(tap(true)).waitTicks(2).run(tap(false)).waitTicks(1);
        still(s, "chase_1");
        s.waitTicks(5);
        still(s, "chase_2");
        s.waitTicks(25);
        still(s, "chase_3");
        s.run(BodyScenes::ready).waitTicks(30);
        s.check("the view comes back", mc -> mc.options.getCameraType() == CameraType.FIRST_PERSON ? null : "" + mc.options.getCameraType());
        s.run(mc -> Config.get().view.chase = false).run(cmd("tp @p 0.5 {g} 0.5"));
    }

    /** The wing from every side on another flyer, the way others see it, and every move as a clip. */
    private static void cloth(Script s) {
        s.run(cmd("gamerule send_command_feedback false")).run(cmd("gamemode spectator @p")).run(cmd("time set 2000")).run(mc -> mc.options.fov().set(50)).run(cmd("tp @p 0.5 {g90} 0.5")).waitTicks(20);
        float[][] views = {{0, -12, 4.2f}, {180, -8, 4.2f}, {90, 4, 4.2f}, {35, 35, 4.4f}, {145, -35, 4.4f}, {0, 75, 4.4f}};
        s.run(Pilot.spawn(0.5, 90, 0.5, 0, -1)).run(mc -> Pilot.now.open(0, -2, 9));
        for (int i = 0; i < views.length; i++) {
            float[] v = views[i];
            s.run(Pilot.ride(v[0], v[1], v[2])).each(i == 0 ? 45 : 4, Pilot::follow);
            shot(s, "look_" + i, 1);
        }
        int[] dyes = {0xB02E26, 0x3C44AA, 0x1D1D21, 0x5E7C16, 0xFED83D};
        for (int i = 0; i < dyes.length; i++) {
            s.run(Pilot.spawn(0.5, 90, 0.5, 0, dyes[i])).run(mc -> Pilot.now.open(0, -2, 9)).run(Pilot.ride(i == 2 ? 0 : 25, i == 4 ? 30 : -14, 4.6f)).each(45, Pilot::follow);
            shot(s, "dye_" + i, 1);
        }
        for (int i = 0; i < 4; i++) {
            int n = i;
            s.run(Pilot.spawn(0.5, 90, 0.5, 0, -1)).run(mc -> banner(mc, n)).run(mc -> Pilot.now.open(0, -2, 9))
                .run(Pilot.ride(n == 3 ? 0 : 15, n == 3 ? -30 : 40, 4.6f)).each(45, Pilot::follow);
            shot(s, "banner_" + i, 1);
        }
        s.run(Pilot.spawn(0.5, 200, 0.5, 0, -1)).run(mc -> Pilot.now.open(0, -2, 9)).run(mc -> Pilot.now.pitch = 60).run(Pilot.ride(60, 20, 11)).each(55, Pilot::follow);
        shot(s, "thread_dive", 1);
        s.run(Pilot.spawn(0.5, 200, 0.5, 0, -1)).run(mc -> Pilot.now.open(0, -2, 9)).run(mc -> Pilot.now.pitch = 60).run(Pilot.ride(160, 35, 13)).each(45, Pilot::follow)
            .run(mc -> Pilot.now.pitch = 20).each(14, mc -> {
                Pilot.now.yaw += 6;
                Pilot.follow(mc);
            });
        shot(s, "thread_turn", 1);
        s.run(Pilot.spawn(0.5, 200, 0.5, 0, -1)).run(mc -> Pilot.now.open(0, -2, 9)).run(Pilot.ride(60, 20, 11)).each(70, Pilot::follow);
        shot(s, "thread_cruise", 1);
        s.run(Pilot.spawn(0.5, 90, 0.5, 0, -1)).run(mc -> Pilot.now.getMainHandItem().setDamageValue(479)).run(mc -> Pilot.now.open(0, -2, 9)).run(Pilot.ride(0, -14, 5)).each(45, Pilot::follow);
        shot(s, "torn", 1);
        s.run(Pilot.spawn(0.5, 90, 0.5, 0, -1)).run(mc -> Pilot.now.open(0, -2, 9));
        for (int far : new int[] {10, 30}) {
            s.run(Pilot.ride(0, -20, far)).each(30, Pilot::follow);
            shot(s, "far_" + far, 1);
        }
        // opening after a run off an edge, from the side
        s.run(Pilot.spawn(0.5, 90, 0.5, 0, 0xB02E26)).run(mc -> Pilot.now.setDeltaMovement(0, 0.1, 0.28)).run(Pilot.ride(80, 4, 5.2f)).each(9, Pilot::follow)
            .run(mc -> SelfTest.startCapture("m_open", 150)).each(2, Pilot::follow).run(mc -> Pilot.now.open(0, -3.4, 5.6)).each(60, Pilot::follow);
        done(s);
        s.run(Pilot.ride(150, 6, 4.4f)).each(6, Pilot::follow).run(mc -> SelfTest.startCapture("m_fold", 90)).each(4, Pilot::follow).run(mc -> Pilot.now.fold()).each(12, Pilot::follow)
            .run(mc -> Pilot.now.open(0, -3.4, 7)).each(20, Pilot::follow);
        done(s);
        // left and right
        s.run(Pilot.ride(0, 6, 5)).run(mc -> SelfTest.startCapture("m_turn", 180))
            .each(22, mc -> steer(mc, 7, 0)).each(22, mc -> steer(mc, -9, 0)).each(16, mc -> steer(mc, 0, 0));
        done(s);
        // a dive and the pull out of it
        s.run(Pilot.ride(75, 3, 5.4f)).run(mc -> SelfTest.startCapture("m_dive", 210)).run(mc -> Pilot.now.forward = 1).each(34, mc -> steer(mc, 0, 0))
            .run(mc -> Pilot.now.forward = -1).each(36, mc -> steer(mc, 0, 0)).run(mc -> Pilot.now.forward = 0);
        done(s);
        // slow: the cloth goes slack; then lift fills it
        s.run(mc -> Pilot.now.forward = -1).each(50, Pilot::follow).run(Pilot.ride(30, -14, 4.6f)).run(mc -> SelfTest.startCapture("m_stall", 90)).each(30, Pilot::follow);
        done(s);
        s.run(mc -> Pilot.now.forward = 0).each(20, Pilot::follow).run(mc -> SelfTest.startCapture("m_lift", 120)).each(8, Pilot::follow).run(mc -> Pilot.now.lift = 4).each(34, Pilot::follow);
        done(s);
        // landing, the eye on the ground
        s.run(Pilot.spawn(0.5, 9, 0.5, 0, 0x3C44AA)).run(mc -> Pilot.now.open(0, -1, 8)).run(Pilot.ride(90, 0, 6)).each(36, Pilot::follow).run(Pilot.stay(-6, 1.7, 34)).each(3, Pilot::follow)
            .until("near the ground", 300, mc -> {
                Pilot.follow(mc);
                return Pilot.now.getY() - ground < 1.9;
            }).run(mc -> spotAhead(mc)).run(mc -> SelfTest.startCapture("m_land", 120)).each(42, Pilot::follow);
        done(s);
        s.run(Pilot.gone()).run(mc -> mc.options.fov().set(70)).run(cmd("gamemode survival @p")).run(cmd("tp @p 0.5 {g} 0.5"));
    }

    private static void banner(Minecraft mc, int which) {
        //? if >=1.20.5 {
        var patterns = mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        DyeColor base = List.of(DyeColor.RED, DyeColor.BLACK, DyeColor.BLUE, DyeColor.WHITE).get(which);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
        switch (which) {
            case 0 -> layers.add(patterns.getOrThrow(BannerPatterns.CROSS), DyeColor.WHITE);
            case 1 -> layers.add(patterns.getOrThrow(BannerPatterns.CREEPER), DyeColor.GREEN);
            case 2 -> layers.add(patterns.getOrThrow(BannerPatterns.STRIPE_MIDDLE), DyeColor.YELLOW).add(patterns.getOrThrow(BannerPatterns.BORDER), DyeColor.WHITE);
            default -> layers.add(patterns.getOrThrow(BannerPatterns.GRADIENT), DyeColor.LIGHT_BLUE).add(patterns.getOrThrow(BannerPatterns.FLOWER), DyeColor.BLACK);
        }
        Pilot.now.getMainHandItem().set(DataComponents.BASE_COLOR, base);
        Pilot.now.getMainHandItem().set(DataComponents.BANNER_PATTERNS, layers.build());
        //?} else {
        /*var tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("Base", List.of(DyeColor.RED, DyeColor.BLACK, DyeColor.BLUE, DyeColor.WHITE).get(which).getId());
        var list = new net.minecraft.nbt.ListTag();
        for (String[] layer : new String[][][] {{{"cr", "0"}}, {{"cre", "13"}}, {{"ms", "4"}, {"bo", "0"}}, {{"gra", "3"}, {"flo", "15"}}}[which]) {
            var one = new net.minecraft.nbt.CompoundTag();
            one.putString("Pattern", layer[0]);
            one.putInt("Color", Integer.parseInt(layer[1]));
            list.add(one);
        }
        tag.put("Patterns", list);
        net.minecraft.world.item.BlockItem.setBlockEntityData(Pilot.now.getMainHandItem(), net.minecraft.world.level.block.entity.BlockEntityType.BANNER, tag);
        *///?}
    }

    private static void spotAhead(Minecraft mc) {
        Pilot.stay(Pilot.now.getX() - 5.5, 1.5, Pilot.now.getZ() + 5).accept(mc);
    }

    private static void steer(Minecraft mc, float turn, float pitch) {
        Pilot.now.yaw += turn;
        Pilot.now.pitch = pitch;
        Pilot.follow(mc);
    }

    private static void shot(Script s, String name, int frames) {
        s.capture(name, frames);
        done(s);
    }

    private static void done(Script s) {
        s.until("frames", 1200, mc -> {
            Pilot.follow(mc);
            return !SelfTest.capturing();
        });
    }
}
