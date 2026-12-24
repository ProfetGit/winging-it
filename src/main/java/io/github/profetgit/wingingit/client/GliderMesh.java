package io.github.profetgit.wingingit.client;

import com.google.gson.Gson;
import com.mojang.math.Axis;
import io.github.profetgit.wingingit.WingingIt;
import java.io.Reader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * The stand-in wing (dev/art/glider.py makes it from the November model): quads in blocks, the grip bar at the origin,
 * nose to -z, up +y. The wings fold towards the keel while it opens.
 */
public final class GliderMesh {
    private static final Identifier TEXTURE = WingingIt.id("textures/entity/glider.png"), FILE = WingingIt.id("meshes/glider.json");
    private static float[][] quads;
    private static float[][] normals;

    private GliderMesh() {}

    private static float[][] quads() {
        if (quads != null) return quads;
        float[][] q;
        try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(FILE)) {
            q = new Gson().fromJson(r, float[][].class);
        } catch (Exception e) {
            WingingIt.LOG.error("Winging It: the glider model can't be read", e);
            q = new float[0][];
        }
        normals = new float[q.length][];
        for (int i = 0; i < q.length; i++) {
            float[] a = q[i];
            float ux = a[6] - a[1], uy = a[7] - a[2], uz = a[8] - a[3], vx = a[16] - a[1], vy = a[17] - a[2], vz = a[18] - a[3];
            float nx = vy * uz - vz * uy, ny = vz * ux - vx * uz, nz = vx * uy - vy * ux;
            float len = Math.max(1e-9f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
            normals[i] = new float[] {nx / len, ny / len, nz / len};
        }
        return quads = q;
    }

    /** Draws it at the pose's origin, {@code open} 0..1. */
    public static void draw(Draw d, float open, int light) {
        float[][] all = quads();
        float o = open * open * (3 - 2 * open);
        for (int side = -1; side <= 1; side++) {
            int s = side;
            d.pose.pushPose();
            if (side != 0 && o < 1) {
                // folded back along the keel, swinging out from the nose
                d.pose.translate(side * 0.06f, 0.7f, -0.7f);
                d.pose.rotateDegrees(Axis.YP, -side * 78 * (1 - o));
                d.pose.rotateDegrees(Axis.ZP, -side * 30 * (1 - o));
                d.pose.scale(0.45f + 0.55f * o, 1, 1);
                d.pose.translate(-side * 0.06f, -0.7f, 0.7f);
            }
            d.cutout(TEXTURE, out -> {
                for (int i = 0; i < all.length; i++) {
                    float[] q = all[i], n = normals[i];
                    if ((int) q[0] != s) continue;
                    for (int v = 0; v < 4; v++) {
                        int k = 1 + v * 5;
                        out.corner(q[k], q[k + 1], q[k + 2], q[k + 3], q[k + 4], -1, light, n[0], n[1], n[2]);
                    }
                }
            });
            d.pose.popPose();
        }
    }
}
