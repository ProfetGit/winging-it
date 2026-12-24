package io.github.profetgit.wingingit.old;

/** The part of the later game's colour helper the mod uses. */
public final class ARGB {
    private ARGB() {}

    public static int color(int a, int r, int g, int b) {
        return a << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | b & 0xFF;
    }

    public static int colorFromFloat(float a, float r, float g, float b) {
        return color(channel(a), channel(r), channel(g), channel(b));
    }

    private static int channel(float v) {
        return (int) Math.floor(v * 255);
    }

    public static int red(int c) {
        return c >> 16 & 0xFF;
    }

    public static int green(int c) {
        return c >> 8 & 0xFF;
    }

    public static int blue(int c) {
        return c & 0xFF;
    }

    public static int white(int alpha) {
        return alpha << 24 | 0xFFFFFF;
    }

    public static int scaleRGB(int c, float scale) {
        return color(c >>> 24, Math.min((int) (red(c) * scale), 255), Math.min((int) (green(c) * scale), 255), Math.min((int) (blue(c) * scale), 255));
    }
}
