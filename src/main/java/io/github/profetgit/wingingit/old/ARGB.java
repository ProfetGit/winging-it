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

    /** Mixed as light mixes, in the same 1023 steps the later game uses. */
    public static int linearLerp(float a, int from, int to) {
        return color(mix(a, from >>> 24, to >>> 24), light(a, red(from), red(to)), light(a, green(from), green(to)), light(a, blue(from), blue(to)));
    }

    private static int mix(float a, int from, int to) {
        return from + (int) Math.floor(a * (to - from));
    }

    private static int light(float a, int from, int to) {
        float v = mix(a, linear(from), linear(to)) / 1023f;
        return Math.round((float) (v >= 0.0031308f ? 1.055 * Math.pow(v, 0.4166666666666667) - 0.055 : 12.92f * v) * 255);
    }

    private static int linear(int srgb) {
        float v = srgb / 255f;
        return Math.round((float) (v >= 0.04045f ? Math.pow((v + 0.055) / 1.055, 2.4) : v / 12.92f) * 1023);
    }
}
