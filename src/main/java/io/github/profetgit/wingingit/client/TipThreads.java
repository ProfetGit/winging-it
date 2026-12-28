package io.github.profetgit.wingingit.client;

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
 * cloth. From some way off, the steps that only lie on a straight line are left out, or many flyers cost too much.
 */
public final class TipThreads {
    /** Ticks a point of a thread lasts, and points in a tick. */
    private static final int KEEP = 18, FINE = 8;
    /** Blocks behind the tip in which a thread appears. */
    private static final double START = 0.35;

    /** From here on spare points are left out, blocks: past where a thread fades out before the eye. */
    private static final double FAR = 7;
    /** How far off the thread a spare point may lie, blocks, and how many ticks a straight piece spans at most. */
    private static final double SLACK = 0.004;
    private static final int LONG = 3;

    private static final class Point {
        final Vec3 left, right;
        final float strong;
        /** The points beside it show the thread just as well. */
        boolean spare;

        Point(Vec3 left, Vec3 right, float strong) {
            this.left = left;
            this.right = right;
            this.strong = strong;
        }
    }

    private final Deque<Point> points = new ArrayDeque<>();
    private Player owner;
    private GlidePose pose;
    private float was;
    private int since;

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
        spare(1);
        if (++since >= LONG) {
            since = 0;
            spare(LONG);
        }
    }

    /** Looks through that many ticks before the newest, which grows and fades in point by point. */
    private void spare(int ticks) {
        List<Point> all = points.stream().skip(FINE).limit(ticks * FINE + 1).toList();
        if (all.size() < 3) return;
        for (int i = 1; i < all.size() - 1; i++) all.get(i).spare = true;
        split(all, 0, all.size() - 1);
    }

    private static void split(List<Point> all, int from, int to) {
        Point a = all.get(from), b = all.get(to);
        int worst = -1;
        double most = SLACK;
        for (int i = from + 1; i < to; i++) {
            Point p = all.get(i);
            double t = (i - from) / (double) (to - from);
            double off = Math.max(p.left.distanceTo(a.left.lerp(b.left, t)), p.right.distanceTo(a.right.lerp(b.right, t)));
            off = Math.max(off, Math.abs(p.strong - Mth.lerp(t, a.strong, b.strong)) * 0.1);
            if (off <= most) continue;
            most = off;
            worst = i;
        }
        if (worst < 0) return;
        all.get(worst).spare = false;
        split(all, from, worst);
        split(all, worst, to);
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
        if (mc.level == null) return;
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
        d.glow(Threads.ART, q -> {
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

    private static final double SOLID_ALL = 0.9;

    private void draw(Draw.Quads out, Vec3 cam, float partial, boolean left, double thick, double solid, double near) {
        Vec3 a = null, b = null, last = null;
        float alphaO = 0;
        double gone = 0;
        int i = 0;
        for (Point p : points) {
            // the newest tick is still being drawn: only as far as the wing has come
            double age = partial - 1 + i++ / (double) FINE;
            if (age < 0 || p.spare && (left ? p.left : p.right).distanceToSqr(cam) > FAR * FAR) continue;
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
            float alpha = (float) Math.min(1, SOLID_ALL * solid * p.strong * Math.pow(1 - old, 1.4) * Mth.clamp(gone / START, 0, 1)
                * Mth.clamp((dist - 2.2) / 3.5, 0, 1) * Mth.clamp((96 - dist) / 30, 0, 1));
            across = across.scale(Threads.TALL * Threads.thin(dist) * thick * (1 - 0.85 * old) / 2 / wide);
            // the strip must not turn over where the thread runs past the line of sight
            if (across.dot(a.subtract(b)) < 0) across = across.scale(-1);
            Vec3 c = here.add(across), e = here.subtract(across);
            if (alpha > 0 || alphaO > 0) Threads.piece(out, a.scale(near), b.scale(near), 0.25f, alphaO, c.scale(near), e.scale(near), 0.25f, alpha);
            a = c;
            b = e;
            alphaO = alpha;
        }
    }
}
