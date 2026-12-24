package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.Rows;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.Draw;
import io.github.profetgit.wingingit.client.GlidePose;
import io.github.profetgit.wingingit.client.GliderMesh;
import io.github.profetgit.wingingit.item.GliderItem;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/**
 * What the previews share: a window of 198 x 150 in a pool of light, a side-on camera over a few blocks, the player with
 * the real wing, the mod's own wind strokes, and the one line that says an option is off.
 */
abstract class Scene extends Preview {
    static final int W = 198, H = 150, FULL = 0xF000F0;
    private static final Identifier GLOW = WingingIt.id("textures/gui/preview/glow.png"), SHADOW = WingingIt.id("textures/gui/preview/shadow_item.png");
    private static final Identifier LONG_ART = WingingIt.id("textures/misc/wind_line.png"), SHORT_ART = WingingIt.id("textures/misc/wind_line_short.png");
    private static final Identifier ICON = WingingIt.id("textures/item/glider.png"), ICON_STRAPS = WingingIt.id("textures/item/glider_overlay.png");
    static final Identifier STONE = block("stone"), GRASS = block("grass_block_top"), DIRT = block("dirt");
    static final int GRASS_TINT = 0xFF91BD59;

    /** Left and top of the window, set each frame. */
    int ox, oy;

    static Identifier block(String name) {
        return Identifier.withDefaultNamespace("textures/block/" + name + ".png");
    }

    static String t(String key, Object... args) {
        return I18n.get("wingingit.preview." + key, args);
    }

    /** Loop length in ms. */
    abstract float period();

    /** Changes when a setting the scene reads changes: the loop then starts over. */
    abstract int signature();

    /** The line along the bottom while the option is off, else null. */
    String off() {
        return null;
    }

    abstract void draw(Gfx g, Ctx c, float ms);

    @Override
    public void render(Gfx g, Ctx c, int x, int y, int w, int h) {
        ox = x + (w - W) / 2;
        oy = y + (h - H) / 2;
        g.blit(GLOW, ox, oy, 0, 0, W, H, W * 2, H * 2, W * 2, H * 2);
        draw(g, c, clock(c, signature(), period()));
        String off = off();
        if (off == null) return;
        List<String> lines = Rows.wrap(g, off, Math.min(w, W) - 8, 2);
        int top = oy + H - 3 - lines.size() * 10;
        for (int i = 0; i < lines.size(); i++) g.vanilla(lines.get(i), ox + (W - g.vanillaWidth(lines.get(i))) / 2, top + i * 10 + 1, 0xFFF0A566, true);
    }

    void stage(Gfx g, Stage3d.Painter painter) {
        Stage3d.submit(g, ox, oy, W, H, painter);
    }

    static float ease(float ms, float from, float length) {
        float v = Math.clamp((ms - from) / length, 0, 1);
        return v * v * (3 - 2 * v);
    }

    /** The glider's own picture; outside a world the game has no item to draw. */
    static void glider(Gfx g, int x, int y) {
        g.blit(ICON, x, y, 0, 0, 16, 16, 16, 16, 0xFF000000 | GliderItem.CREAM);
        g.blit(ICON_STRAPS, x, y, 0, 0, 16, 16, 16, 16);
    }

    /** A soft contact shadow centred under something. */
    void shadow(Gfx g, float cx, float cy, int width) {
        g.blit(SHADOW, Math.round(ox + cx - width / 2f), Math.round(oy + cy - width / 4f), 0, 0, width, width / 2, 64, 32, 64, 32);
    }

    /**
     * Looks at the blocks from the front, a little from above: x runs right, y up, z towards the eye. The world's origin
     * lands at (cx, cy) of the window, one block is {@code size} pixels.
     */
    static void camera(PoseStack ps, float cx, float cy, float size, float pitch) {
        ps.translate(cx, cy, 0);
        ps.scale(size, size, size);
        ps.rotateDegrees(Axis.ZP, 180);
        ps.rotateDegrees(Axis.XP, -pitch);
        ps.rotateDegrees(Axis.YP, 180);
    }

    /** A block, or any box, with its min corner at (x, y, z). */
    static void box(PoseStack ps, SubmitNodeCollector out, Identifier side, Identifier top, int topTint, int light,
                    float x, float y, float z, float w, float h, float d) {
        Draw draw = new Draw(ps, out);
        float x1 = x + w, y1 = y + h, z1 = z + d, u = Math.min(1, w), v = Math.min(1, h), s = Math.min(1, d);
        draw.cutout(top, q -> quad(q, topTint, light, 0, 1, 0, x, y1, z, 0, 0, x, y1, z1, 0, s, x1, y1, z1, u, s, x1, y1, z, u, 0));
        draw.cutout(side, q -> {
            int c = -1;
            quad(q, c, light, 0, 0, 1, x, y1, z1, 0, 0, x, y, z1, 0, v, x1, y, z1, u, v, x1, y1, z1, u, 0);
            quad(q, c, light, 0, 0, -1, x1, y1, z, 0, 0, x1, y, z, 0, v, x, y, z, u, v, x, y1, z, u, 0);
            quad(q, c, light, -1, 0, 0, x, y1, z, 0, 0, x, y, z, 0, v, x, y, z1, s, v, x, y1, z1, s, 0);
            quad(q, c, light, 1, 0, 0, x1, y1, z1, 0, 0, x1, y, z1, 0, v, x1, y, z, s, v, x1, y1, z, s, 0);
        });
    }

    private static void quad(Draw.Quads q, int argb, int light, float nx, float ny, float nz, float... c) {
        for (int i = 0; i < 4; i++) q.corner(c[i * 5], c[i * 5 + 1], c[i * 5 + 2], c[i * 5 + 3], c[i * 5 + 4], argb, light, nx, ny, nz);
    }

    /**
     * Country seen from high up: a grass top, and stone sides {@code h} deep, shaded by face like the world's blocks but
     * lit fully, fading towards the sky by {@code haze}.
     */
    static void flatBox(PoseStack ps, SubmitNodeCollector out, float x, float y, float z, float w, float h, float d, float lit, float haze) {
        float x1 = x + w, y1 = y + h, z1 = z + d, alpha = 1 - 0.7f * haze;
        Stage3d.flat(ps, out, GRASS, q -> both(q, ARGB.colorFromFloat(alpha, 0.5f * lit, 0.68f * lit, 0.32f * lit),
            x, y1, z, 0, 0, x, y1, z1, 0, 1, x1, y1, z1, 1, 1, x1, y1, z, 1, 0));
        if (h <= 0) return;
        float v = h / w;
        Stage3d.flat(ps, out, STONE, q -> {
            int front = ARGB.colorFromFloat(alpha, 0.8f * lit, 0.8f * lit, 0.8f * lit), side = ARGB.colorFromFloat(alpha, 0.6f * lit, 0.6f * lit, 0.6f * lit);
            both(q, front, x, y1, z1, 0, 0, x, y, z1, 0, v, x1, y, z1, 1, v, x1, y1, z1, 1, 0);
            both(q, side, x, y1, z, 0, 0, x, y, z, 0, v, x, y, z1, 1, v, x, y1, z1, 1, 0);
            both(q, side, x1, y1, z1, 0, 0, x1, y, z1, 0, v, x1, y, z, 1, v, x1, y1, z, 1, 0);
        });
    }

    /** A quad from x, y, z, u, v per corner, wound both ways: whichever faces the eye is drawn. */
    private static void both(Stage3d.Quad q, int argb, float... c) {
        for (int i = 0; i < 4; i++) q.corner(c[i * 5], c[i * 5 + 1], c[i * 5 + 2], c[i * 5 + 3], c[i * 5 + 4], argb);
        for (int i = 3; i >= 0; i--) q.corner(c[i * 5], c[i * 5 + 1], c[i * 5 + 2], c[i * 5 + 3], c[i * 5 + 4], argb);
    }

    /** A column of stone blocks with grass on top, its top at {@code tall}. */
    static void pillar(PoseStack ps, SubmitNodeCollector out, float x, float z, int tall) {
        for (int y = 0; y < tall; y++) {
            boolean last = y == tall - 1;
            box(ps, out, last ? block("grass_block_side") : STONE, last ? GRASS : STONE, last ? GRASS_TINT : -1, FULL, x, y, z, 1, 1, 1);
        }
    }

    /**
     * The player, feet at (x, y, z). {@code facing} is degrees: 0 towards the eye, -90 to the right. {@code open} 0..1
     * unfolds the wing and raises the arms; {@code walk} is the walk cycle's position, NaN standing still.
     */
    static void player(PoseStack ps, SubmitNodeCollector out, float x, float y, float z, float facing, float open, float bank, float nose,
                       float ms, float walk) {
        AvatarRenderState s = Stage3d.playerState();
        s.bodyRot = facing;
        s.ageInTicks = ms / 50;
        if (!Float.isNaN(walk)) {
            s.walkAnimationPos = walk;
            s.walkAnimationSpeed = 0.7f;
        }
        s.setData(GlidePose.KEY, open > 0 ? still(open, bank, nose, facing) : null);
        ps.pushPose();
        ps.translate(x, y, z);
        Stage3d.player(ps, out, s);
        ps.popPose();
    }

    static void wing(PoseStack ps, SubmitNodeCollector out) {
        GliderMesh.draw(new Draw(ps, out), still(1, 0, 0, 0), FULL);
    }

    /** The cloth keeps moving while a loop starts over. */
    static GlidePose.Shown still(float open, float bank, float nose, float facing) {
        return GlidePose.Shown.still(open, bank, nose, facing, Util.getMillis() % 3_600_000 / 1000f);
    }

    interface Path {
        Vec3 at(double s);
    }

    /**
     * One wind stroke as the world draws it: the mod's own art laid along a path, its head {@code head} blocks along.
     * {@code eye} is the direction to the camera.
     */
    static void stroke(PoseStack ps, SubmitNodeCollector out, Path path, double length, double head, boolean brief, double pixel,
                       double alpha, int frame, Vec3 eye) {
        double long_ = (brief ? 48 : 96) * pixel, tail = head - long_;
        double from = Math.max(0, tail), to = Math.min(length, head);
        if (to - from < pixel || alpha <= 0.02) return;
        int n = Math.max(1, (int) Math.ceil((to - from) / 0.4));
        Vec3[] top = new Vec3[n + 1], bottom = new Vec3[n + 1];
        float[] a = new float[n + 1], u = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            double s = from + (to - from) * i / n;
            Vec3 at = path.at(s), along = path.at(s + 0.2).subtract(path.at(s - 0.2));
            Vec3 across = along.cross(eye).normalize();
            if (across.y < 0) across = across.scale(-1);
            across = across.scale(9 * pixel / 2);
            top[i] = at.add(across);
            bottom[i] = at.subtract(across);
            u[i] = (float) Math.clamp((s - tail) / long_, 0, 1);
            double ends = Math.min(1, Math.min(s / 1.5, (length - s) / 1.5));
            a[i] = (float) (alpha * Math.max(0, ends));
        }
        float v0 = Math.floorMod(frame, 4) / 4f, v1 = v0 + 0.25f;
        Stage3d.flat(ps, out, brief ? SHORT_ART : LONG_ART, q -> {
            for (int i = 0; i < n; i++) {
                int j = i + 1, ci = ARGB.colorFromFloat(a[i], 1, 1, 1), cj = ARGB.colorFromFloat(a[j], 1, 1, 1);
                // both ways round: whichever faces the eye is the one drawn
                corner(q, top[i], u[i], v0, ci);
                corner(q, top[j], u[j], v0, cj);
                corner(q, bottom[j], u[j], v1, cj);
                corner(q, bottom[i], u[i], v1, ci);
                corner(q, bottom[i], u[i], v1, ci);
                corner(q, bottom[j], u[j], v1, cj);
                corner(q, top[j], u[j], v0, cj);
                corner(q, top[i], u[i], v0, ci);
            }
        });
    }

    private static void corner(Stage3d.Quad q, Vec3 p, float u, float v, int argb) {
        q.corner((float) p.x, (float) p.y, (float) p.z, u, v, argb);
    }

    static Vec3 eye(float pitch) {
        double p = Math.toRadians(pitch);
        return new Vec3(0, Math.sin(p), Math.cos(p));
    }
}
