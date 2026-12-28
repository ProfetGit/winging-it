package io.github.profetgit.wingingit.selftest;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import java.util.List;
import net.minecraft.world.entity.player.Player;

/** Scene {@code boost}: skimming fast and low charges a soar, looking up spends it. */
final class AirScenes {
    private AirScenes() {}

    static void build(Script s, String only) {
        if (only.equals("all") || List.of(only.split("[,+]")).contains("boost")) boost(s);
    }

    private static void boost(Script s) {
        day(s);
        go(s, 1000.5, 0, 600.5);
        double[] at = {0, 0, 0};
        launch(s, 1000.5, 30, 600.5);
        s.each(220, mc -> {
            Player p = mc.player;
            GlidePhysics f = Glide.of(p).flight;
            if (f == null) return;
            if (at[0] == 0 && f.charge > 0.9) {
                at[0] = p.getY();
                SelfTest.startCapture("soar", 80);
            }
            at[2] = Math.max(at[2], f.charge);
            if (at[0] > 0) at[1] = Math.max(at[1], p.getY());
            Scenarios.aim(p, -90, at[0] > 0 ? -20 : p.getY() - Scenarios.ground > 3 ? 35 : 4);
        });
        s.check("skimming charges", mc -> at[2] > 0.9 ? null : "charge " + at[2])
            .check("looking up soars", mc -> at[1] - at[0] > 12 ? null : "rose " + (at[1] - at[0]))
            .check("the server allows it", mc -> Scenarios.server(mc) ? null : "folded");
        go(s, 0.5, 0, 0.5);
    }

    // ------------------------------------------------------------------ helpers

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
}
