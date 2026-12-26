package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Two threads the wing tips draw behind them in flight, fuller in a swoop, a hard turn, a roll or at great speed.
 * Every tick is kept in {@code FINE} steps of the very pose that is drawn, so a thread is round in a roll and starts at the
 * cloth.
 */
public final class TipThreads {
    /** Ticks a point of a thread lasts, and points in a tick. */
    private static final int KEEP = 18, FINE = 8;
    /** Blocks behind the tip in which a thread appears. */
    private static final double START = 0.35;

    private record Point(Vec3 left, Vec3 right, float strong) {}

    private final Deque<Point> points = new ArrayDeque<>();
    private Player owner;
    private GlidePose pose;
    private float was;

    /** Every tick, with how hard the wing works, 0..1. */
    void tick(Player p, GlidePose pose, float strong) {
        owner = p;
        this.pose = pose;
        if (strong <= 0 && was <= 0 && !any()) {
            points.clear();
            return;
        }
        for (int i = 1; i <= FINE; i++) {
            float t = i / (float) FINE;
            GlidePose.Shown s = pose.at(t);
            points.addFirst(new Point(GlidePose.tip(p, s, -1, t), GlidePose.tip(p, s, 1, t), Mth.lerp(t, was, strong)));
        }
        was = strong;
        while (points.size() > KEEP * FINE + 1) points.removeLast();
    }

    void clear() {
        points.clear();
        was = 0;
    }

    /** Folded: what is in the air fades from behind. */
    void fade() {
        for (int i = 0; i < 2 * FINE && !points.isEmpty(); i++) points.removeLast();
        was = 0;
    }

    private boolean any() {
        for (Point p : points) if (p.strong > 0.02f) return true;
        return false;
    }

    static void submit(Draw d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || Config.get().lines.count == 0) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        List<TipThreads> out = new ArrayList<>();
        for (Player p : mc.level.players()) {
            // from under your own wing they start beside your ears
            if (p instanceof LocalPlayer && mc.options.getCameraType().isFirstPerson()) continue;
            TipThreads t = GlidePose.of(p).tips;
            if (t.any() && p.distanceToSqr(cam) < 96 * 96) out.add(t);
        }
        if (out.isEmpty()) return;
        d.glow(WindLines.ART, q -> {
            for (TipThreads t : out) {
                // a soft wide glow under a bright core
                for (boolean left : new boolean[] {true, false}) {
                    t.draw(q, cam, partial, left, 3.6, 0.28, 1);
                    // a hair nearer the eye, or the two flicker through each other
                    t.draw(q, cam, partial, left, 1.5, 1.3, 0.99);
                }
            }
        });
    }

    private void draw(Draw.Quads out, Vec3 cam, float partial, boolean left, double thick, double solid, double near) {
        Vec3 a = null, b = null, last = null;
        float alphaO = 0;
        double gone = 0;
        int i = 0;
        for (Point p : points) {
            // the newest tick is still being drawn: only as far as the wing has come
            double age = partial - 1 + i++ / (double) FINE;
            if (age < 0) continue;
            if (last == null && age > 0) {
                Vec3 tip = GlidePose.tip(owner, pose.at(partial), left ? -1 : 1, partial).subtract(cam);
                last = tip;
                a = b = tip;
            }
            Vec3 here = (left ? p.left : p.right).subtract(cam);
            if (last != null) gone += here.distanceTo(last);
            Vec3 along = last == null ? null : here.subtract(last);
            last = here;
            if (along == null) {
                a = b = here;
                continue;
            }
            Vec3 across = along.cross(here);
            double wide = across.length();
            if (wide < 1e-7) continue;
            double dist = here.length(), old = Mth.clamp(age / KEEP, 0, 1);
            // it is gone before it comes near the eye, or it would be a cable across the view
            float alpha = (float) Math.min(1, Config.get().lines.alpha * solid * p.strong * Math.pow(1 - old, 1.4) * Mth.clamp(gone / START, 0, 1)
                * Mth.clamp((dist - 2.2) / 3.5, 0, 1) * Mth.clamp((96 - dist) / 30, 0, 1));
            across = across.scale(WindLines.TALL * WindLines.thin(dist) * thick * (1 - 0.85 * old) / 2 / wide);
            // the strip must not turn over where the thread runs past the line of sight
            if (across.dot(a.subtract(b)) < 0) across = across.scale(-1);
            Vec3 c = here.add(across), e = here.subtract(across);
            if (alpha > 0 || alphaO > 0) WindLines.piece(out, a.scale(near), b.scale(near), 0.25f, alphaO, c.scale(near), e.scale(near), 0.25f, alpha);
            a = c;
            b = e;
            alphaO = alpha;
        }
    }
}
