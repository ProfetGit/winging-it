package io.github.profetgit.wingingit.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.math.Axis;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.compat.Shaders;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The wing (dev/art/export.py writes meshes/glider.json from the Blockbench model): parts in blocks, the grip bar at the
 * origin, nose to -z, up +y. A fixed bar, the middle cloth, and on each side three cloth panels hinged one to the next,
 * each with a loose hem behind it. The cloth is grey wool that takes the dye, the rest keeps its own colours.
 */
public final class GliderMesh {
    private static final Identifier CLOTH = WingingIt.id("textures/entity/glider_cloth.png"), TORN = WingingIt.id("textures/entity/glider_cloth_torn.png"),
        FRAME = WingingIt.id("textures/entity/glider_frame.png"),
        FILE = WingingIt.id("meshes/glider.json");
    /** Degrees a panel is rolled in when folded, from the middle out. */
    private static final float[] ROLL = {-52, -128, -132};
    /** When each panel starts to unroll, as a share of the opening. */
    private static final float[] START = {0, 0.2f, 0.42f};

    /** Degrees each panel folds up beside a wall. */
    private static final float[] TUCK = {62, 45, 50};

    /** Daylight comes through the wool: its underside is lit from above too, a little dimmer than the top. */
    private static final float THROUGH = 0.86f;
    /** Shader packs cast the wing's shadow on its own underside: this much warm light (of 15) by day makes up for it. */
    private static final int SUNLIT = 15;
    /** Black wool is never pitch black, or the quilting is lost. */
    private static final int DARKEST = 0x3A;

    /** Four corners of x, y, z, u, v; which way it faces; {@code under} cloth seen from below, lit from above. */
    private record Quad(boolean cloth, boolean under, float[] v, float[] flat, float nx, float ny, float nz) {
        boolean faces(Vector3f eye) {
            return (eye.x - v[0]) * nx + (eye.y - v[1]) * ny + (eye.z - v[2]) * nz > 0;
        }
    }

    private static final class Part {
        String name;
        float px, py, pz;
        /** -1 left, 1 right, 0 in the middle; 1..3 for the panels, 0 for the rest; a loose hem. */
        int side, step;
        boolean hem;
        /** The outermost back corner, once it has been asked for. */
        Vector3f corner;
        final List<Part> under = new ArrayList<>();
        final List<Quad> quads = new ArrayList<>();
    }

    private static List<Part> roots;

    private GliderMesh() {}

    /** Read again after a resource reload. */
    public static void forget() {
        roots = null;
        BannerCloth.forget();
    }

    private static List<Part> roots() {
        if (roots != null) return roots;
        List<Part> out = new ArrayList<>();
        try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(FILE)) {
            Map<String, Part> byName = new HashMap<>();
            for (JsonElement e : new Gson().fromJson(r, JsonObject.class).getAsJsonArray("parts")) {
                JsonObject o = e.getAsJsonObject();
                Part p = new Part();
                p.name = o.get("name").getAsString();
                JsonArray at = o.getAsJsonArray("pivot");
                p.px = at.get(0).getAsFloat();
                p.py = at.get(1).getAsFloat();
                p.pz = at.get(2).getAsFloat();
                p.hem = p.name.endsWith("_flap");
                String bone = p.hem ? p.name.substring(0, p.name.length() - 5) : p.name;
                p.side = bone.startsWith("left") ? -1 : bone.startsWith("right") ? 1 : 0;
                p.step = p.side == 0 ? 0 : bone.charAt(bone.length() - 1) - '0';
                for (JsonElement q : o.getAsJsonArray("quads")) {
                    JsonObject quad = q.getAsJsonObject();
                    float[] v = new float[20];
                    JsonArray n = quad.getAsJsonArray("v");
                    // the file goes clockwise, the game wants the outside counter-clockwise
                    for (int i = 0; i < 20; i++) v[(3 - i / 5) * 5 + i % 5] = n.get(i).getAsFloat();
                    String kind = quad.get("t").getAsString();
                    // a seam is the sliver of a side that shows between two boxes: it takes the light of the cloth round it
                    p.quads.add(quad(!kind.equals("frame"), kind.equals("seam"), v));
                }
                byName.put(p.name, p);
                Part parent = o.has("parent") && !o.get("parent").isJsonNull() ? byName.get(o.get("parent").getAsString()) : null;
                (parent == null ? out : parent.under).add(p);
            }
        } catch (Exception e) {
            WingingIt.LOG.error("Winging It: the glider model can't be read", e);
        }
        return roots = out;
    }

    private static Quad quad(boolean cloth, boolean seam, float[] v) {
        float ux = v[5] - v[0], uy = v[6] - v[1], uz = v[7] - v[2], wx = v[15] - v[0], wy = v[16] - v[1], wz = v[17] - v[2];
        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
        float len = Math.max(1e-9f, Mth.sqrt(nx * nx + ny * ny + nz * nz));
        float[] flat = v.clone();
        for (int k = 0; k < 20; k += 5) {
            flat[k + 3] = (v[k] - BannerCloth.LEFT) / BannerCloth.SPAN;
            flat[k + 4] = (v[k + 2] - BannerCloth.NOSE) / BannerCloth.CHORD;
        }
        return new Quad(cloth, seam || cloth && ny / len < -0.5f, v, flat, nx / len, ny / len, nz / len);
    }

    /** Draws it at the pose's origin, the bar in the hands. */
    public static void draw(Draw d, GlidePose.Shown s, int light) {
        draw(d, s, light, false);
    }

    /** {@code far}: some way off in the world, so the sides turned away are left out. */
    public static void draw(Draw d, GlidePose.Shown s, int light, boolean far) {
        // the sun looks at a shader pack's shadows from elsewhere, and a torn wing shows its inside
        boolean half = far && !s.torn() && !Shaders.on();
        float a = s.up();
        d.pose.pushPose();
        // rolled up it is a bundle held at the bar
        float size = 0.55f + 0.45f * a;
        d.pose.translate(0, -0.10f * (1 - a), 0);
        d.pose.scale(size, size * (1 - 0.62f * s.roof()), size);
        Identifier banner = s.design().isEmpty() ? null : BannerCloth.of(s.design(), s.torn(), s.torn() ? TORN : CLOTH, sheets());
        // a design has its colours in the picture itself
        int color = banner != null ? -1 : lift(s.color()), through = through(light);
        // shader packs darken what faces away from the sun once more
        int below = through == light ? ARGB.scaleRGB(color, THROUGH) : ARGB.linearLerp(0.14f, color, -1);
        for (Part p : roots()) part(d, p, s, banner, color, below, light, through, half);
        d.pose.popPose();
    }

    /** Every face of cloth, for laying a picture over the wing. */
    private static List<float[]> sheets() {
        List<float[]> out = new ArrayList<>();
        sheets(roots(), out);
        return out;
    }

    private static void sheets(List<Part> parts, List<float[]> out) {
        for (Part p : parts) {
            for (Quad q : p.quads) if (q.cloth && !q.under) out.add(q.v);
            sheets(p.under, out);
        }
    }

    private static int lift(int color) {
        int top = Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
        if (top >= DARKEST) return color;
        int add = DARKEST - top;
        return ARGB.color(255, ARGB.red(color) + add, ARGB.green(color) + add, ARGB.blue(color) + add);
    }

    private static int through(int light) {
        var level = Minecraft.getInstance().level;
        if (level == null || !Shaders.on()) return light;
        float day = Mth.clamp(1 - level.getSkyDarken() / 9f, 0, 1);
        int glow = Math.round(SUNLIT * day * (light >> 20 & 15) / 15f);
        return light & ~0xFF | Math.max(light & 0xFF, glow << 4);
    }

    private static void part(Draw d, Part p, GlidePose.Shown s, Identifier banner, int color, int below, int light, int through, boolean half) {
        d.pose.pushPose();
        float turn = p.hem ? hem(p, s) : p.side == 0 ? 0 : panel(p, s);
        if (turn != 0) {
            d.pose.translate(p.px, p.py, p.pz);
            // up is up on both sides; the hem swings about its own front edge
            if (p.hem) d.pose.rotateDegrees(Axis.XP, turn);
            else d.pose.rotateDegrees(Axis.ZP, turn * p.side);
            d.pose.translate(-p.px, -p.py, -p.pz);
        }
        quads(d, p, true, banner != null ? banner : s.torn() ? TORN : CLOTH, banner != null, color, below, light, through, half);
        quads(d, p, false, FRAME, false, -1, -1, light, light, half);
        for (Part q : p.under) part(d, q, s, banner, color, below, light, through, half);
        d.pose.popPose();
    }

    /** Where the back corner of a wing tip is, from the pose's origin, with the cloth all out. */
    static Vector3f tip(GlidePose.Shown s, int side) {
        List<Part> chain = new ArrayList<>();
        for (List<Part> from = roots(); from != null; ) {
            List<Part> next = null;
            for (Part p : from) {
                if (p.side != side || p.hem || p.step != chain.size() + 1) continue;
                chain.add(p);
                next = p.under;
                break;
            }
            // the first panel may hang under the middle
            if (next == null && chain.isEmpty() && from == roots()) for (Part p : from) if (p.side == 0 && !p.under.isEmpty()) next = p.under;
            from = next;
        }
        if (chain.isEmpty()) return new Vector3f(side * 1.6f, 0.6f, 0.4f);
        Vector3f at = new Vector3f(corner(chain.get(chain.size() - 1), side));
        for (int i = chain.size() - 1; i >= 0; i--) {
            Part p = chain.get(i);
            at.sub(p.px, p.py, p.pz).rotateZ((float) Math.toRadians(panel(p, s) * p.side)).add(p.px, p.py, p.pz);
        }
        at.y *= 1 - 0.62f * s.roof();
        return at;
    }

    private static Vector3f corner(Part p, int side) {
        if (p.corner != null) return p.corner;
        Vector3f best = null;
        for (Quad q : p.quads) for (int k = 0; k < 20; k += 5) {
            float x = q.v[k], z = q.v[k + 2];
            if (best == null || x * side + z * 0.25f > best.x * side + best.z * 0.25f) best = new Vector3f(x, q.v[k + 1], z);
        }
        return p.corner = best == null ? new Vector3f(p.px, p.py, p.pz) : best;
    }

    private static void quads(Draw d, Part p, boolean cloth, Identifier texture, boolean flat, int color, int below, int light, int through, boolean half) {
        boolean any = false;
        for (Quad q : p.quads) any |= q.cloth == cloth;
        if (!any) return;
        d.cutout(texture, out -> {
            Vector3f eye = half ? out.eye() : null;
            for (Quad q : p.quads) {
                if (q.cloth != cloth || eye != null && !q.faces(eye)) continue;
                float[] v = flat ? q.flat : q.v;
                if (q.under) out.quad(v, below, through, 0, 1, 0);
                else out.quad(v, color, light, q.nx, q.ny, q.nz);
            }
        });
    }

    /** How far a panel is turned up from flat, degrees. */
    private static float panel(Part p, GlidePose.Shown s) {
        int i = p.step - 1;
        float k = Mth.clamp((s.cloth() - START[i]) / (1 - START[2]), 0, 1);
        k = 1 - (1 - k) * (1 - k);
        float far = (i + 1) / 3f;
        // loaded cloth bows upward, tips most; slack cloth hangs; a dive pulls it flat
        float up = (s.fill() - 0.75f) * (4 + 7 * far) - s.fast() * 3 * far;
        up += s.snap() * (5 + 11 * far);
        // a ripple runs outwards
        up += Mth.sin(s.wave() - i * 1.15f + p.side * 0.5f) * (0.7f + 8.5f * s.ripple()) * far;
        // the side on the outside of a turn carries more
        up += s.bank() * -p.side * 0.07f * far;
        up += (p.side < 0 ? s.left() : s.right()) * TUCK[i];
        return ROLL[i] * (1 - k) + up * k;
    }

    /** The loose hem behind a panel: hangs when slow, streams when fast, always moving a little. */
    private static float hem(Part p, GlidePose.Shown s) {
        float phase = p.step * 0.9f + p.side * 1.7f;
        float calm = Mth.sin(s.wave() * 1.35f - phase) * (3 + 4 * s.fast() + 18 * s.ripple());
        float quick = Mth.sin(s.wave() * 3.1f - phase * 1.6f) * (1.2f + 4 * s.fast());
        float hang = 9 - 9 * s.fast() - 5 * (s.fill() - 0.75f) + 8 * s.ripple() - 20 * s.snap();
        return (hang + calm + quick) * s.cloth();
    }
}
