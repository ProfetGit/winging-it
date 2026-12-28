package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/** A thread a hair wide: its drawn art and its pieces. */
public final class Threads {
    /** The drawn thread (wind_line.png): two rows in the middle, one towards both ends. */
    public static final Identifier ART = WingingIt.id("textures/misc/wind_line.png");
    public static final int TALL = 3;
    /** How thin a thread may look far off and how thick close by, as a share of its distance. */
    private static final double HAIR = 0.0026, NEAR = 0.0034;

    private Threads() {}

    /** The size of a drawn pixel: a block's own at most until that is thinner than a hair. */
    static double thin(double dist) {
        return Math.max(Math.min(1 / 16.0, dist * NEAR), dist * HAIR);
    }

    /** One piece of a strip: from the pair a (upper) and b to the pair c and e. */
    static void piece(Draw.Quads out, Vec3 a, Vec3 b, float u0, float alpha0, Vec3 c, Vec3 e, float u1, float alpha1) {
        corners(out, a, u0, 0, alpha0, c, u1, 0, alpha1, e, u1, 1, alpha1, 1);
        corners(out, a, u0, 0, alpha0, e, u1, 1, alpha1, b, u0, 1, alpha0, 1);
    }

    /** One triangle, always the same side out: the back of this type is shaded dark, and a twisted strip shows both. */
    private static void corners(Draw.Quads out, Vec3 a, float ua, float va, float aa, Vec3 b, float ub, float vb, float ab, Vec3 c, float uc, float vc, float ac, float shade) {
        boolean away = b.subtract(a).cross(c.subtract(a)).dot(a) > 0;
        corner(out, a, ua, va, aa, shade);
        if (away) corner(out, b, ub, vb, ab, shade);
        corner(out, c, uc, vc, ac, shade);
        if (!away) corner(out, b, ub, vb, ab, shade);
        corner(out, away ? c : b, away ? uc : ub, away ? vc : vb, away ? ac : ab, shade);
    }

    private static void corner(Draw.Quads out, Vec3 p, float u, float v, float a, float shade) {
        // this type shades by the normal: straight down is its brightest side
        out.corner((float) p.x, (float) p.y, (float) p.z, u, v, ARGB.colorFromFloat(a, shade, shade, Math.min(1, shade * 1.04f)), 0xF000F0, 0, -1, 0);
    }
}
