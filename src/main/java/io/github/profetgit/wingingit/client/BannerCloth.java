package io.github.profetgit.wingingit.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.item.GliderItem;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}
import net.minecraft.resources.Identifier;

/**
 * A banner design on the wing: painted once into a texture that lies flat over the whole cloth, seen from above, with the
 * quilt's own shading kept. The design sits in the middle; its edge colours run out to the wing tips.
 */
final class BannerCloth {
    /** The flat picture: the wing's span and chord in blocks, 16 pixels to the block. */
    static final float LEFT = -1.75f, SPAN = 3.5f, NOSE = -0.88f, CHORD = 1.63f;
    private static final int WIDE = 56, DEEP = 26, DESIGN = 32;
    /** The undyed wool's own grey: a texel this bright takes the design's colour as it is. */
    private static final float WHITE = 229;

    private record Key(List<GliderItem.Paint> design, boolean torn) {}

    /** For each flat pixel, where it lies on the cloth texture: u, v, or nothing. */
    private static float[][] map;
    private static final Map<Key, Identifier> MADE = new HashMap<>();
    private static int count;
    //? if >=26.4 {
    /*// this version leaves closing them to whoever made them
    private static final List<TextureResources> HELD = new java.util.ArrayList<>();
    *///?}

    private BannerCloth() {}

    static void forget() {
        var textures = Minecraft.getInstance().getTextureManager();
        MADE.values().stream().filter(java.util.Objects::nonNull).forEach(textures::release);
        //? if >=26.4 {
        /*HELD.forEach(TextureResources::close);
        HELD.clear();
        *///?}
        MADE.clear();
        map = null;
    }

    /** The texture for this design, made the first time it is seen. Null if the game's pictures can't be read. */
    static Identifier of(List<GliderItem.Paint> design, boolean torn, Identifier wool, List<float[]> cloth) {
        Key key = new Key(design, torn);
        Identifier made = MADE.get(key);
        if (made != null || MADE.containsKey(key)) return made;
        try (NativeImage grain = read(wool)) {
            if (map == null) map = map(cloth);
            float[] flat = new float[WIDE * DEEP * 3];
            for (GliderItem.Paint paint : design) paint(flat, paint);
            NativeImage out = new NativeImage(WIDE, DEEP, true);
            for (int y = 0; y < DEEP; y++) for (int x = 0; x < WIDE; x++) {
                float[] at = map[y * WIDE + x];
                int px = pixel(grain, (int) (at[0] * grain.getWidth()), (int) (at[1] * grain.getHeight()));
                // red and blue swap places in old versions; the wool is grey either way
                float shade = (px >> 8 & 255) / WHITE;
                int i = (y * WIDE + x) * 3;
                put(out, x, y, px >>> 24, channel(flat[i] * shade), channel(flat[i + 1] * shade), channel(flat[i + 2] * shade));
            }
            made = WingingIt.id("banner_cloth/" + count++);
            register(made, out);
        } catch (Exception e) {
            WingingIt.LOG.warn("Winging It: a banner design can't be drawn", e);
            made = null;
        }
        MADE.put(key, made);
        return made;
    }

    private static int channel(float v) {
        return Math.min(255, Math.round(v));
    }

    /** One layer of the banner over what is there: the game's own picture, its front face 20 by 40. */
    private static void paint(float[] flat, GliderItem.Paint paint) throws Exception {
        NativeImage mask = paint.texture() == null ? null : read(paint.texture());
        try {
            int r = paint.rgb() >> 16 & 255, g = paint.rgb() >> 8 & 255, b = paint.rgb() & 255;
            for (int y = 0; y < DEEP; y++) for (int x = 0; x < WIDE; x++) {
                float alpha = 1, light = 1;
                if (mask != null) {
                    float s = Math.clamp((x + 0.5f - (WIDE - DESIGN) / 2f) / DESIGN, 0, 0.999f), t = (y + 0.5f) / DEEP;
                    int unit = mask.getWidth() / 64;
                    int px = pixel(mask, (1 + (int) (s * 20)) * unit, (1 + (int) (t * 40)) * unit);
                    alpha = (px >>> 24) / 255f;
                    light = (px >> 8 & 255) / 255f;
                }
                int i = (y * WIDE + x) * 3;
                flat[i] += (r * light - flat[i]) * alpha;
                flat[i + 1] += (g * light - flat[i + 1]) * alpha;
                flat[i + 2] += (b * light - flat[i + 2]) * alpha;
            }
        } finally {
            if (mask != null) mask.close();
        }
    }

    /** Seen from above: the highest sheet of cloth over each pixel; where there is none, the neighbour's. */
    private static float[][] map(List<float[]> cloth) {
        float[][] out = new float[WIDE * DEEP][];
        float[] height = new float[WIDE * DEEP];
        java.util.Arrays.fill(height, -Float.MAX_VALUE);
        for (float[] q : cloth) {
            for (int[] tri : new int[][] {{0, 5, 10}, {0, 10, 15}}) {
                int a = tri[0], b = tri[1], c = tri[2];
                float det = (q[b + 2] - q[c + 2]) * (q[a] - q[c]) + (q[c] - q[b]) * (q[a + 2] - q[c + 2]);
                if (Math.abs(det) < 1e-6f) continue;
                for (int y = 0; y < DEEP; y++) for (int x = 0; x < WIDE; x++) {
                    float px = LEFT + (x + 0.5f) / WIDE * SPAN, pz = NOSE + (y + 0.5f) / DEEP * CHORD;
                    float i = ((q[b + 2] - q[c + 2]) * (px - q[c]) + (q[c] - q[b]) * (pz - q[c + 2])) / det;
                    float j = ((q[c + 2] - q[a + 2]) * (px - q[c]) + (q[a] - q[c]) * (pz - q[c + 2])) / det;
                    float k = 1 - i - j;
                    if (i < -1e-4f || j < -1e-4f || k < -1e-4f) continue;
                    float h = i * q[a + 1] + j * q[b + 1] + k * q[c + 1];
                    if (h <= height[y * WIDE + x]) continue;
                    height[y * WIDE + x] = h;
                    out[y * WIDE + x] = new float[] {i * q[a + 3] + j * q[b + 3] + k * q[c + 3], i * q[a + 4] + j * q[b + 4] + k * q[c + 4]};
                }
            }
        }
        for (boolean grew = true; grew; ) {
            grew = false;
            float[][] next = out.clone();
            for (int y = 0; y < DEEP; y++) for (int x = 0; x < WIDE; x++) {
                if (out[y * WIDE + x] != null) continue;
                float[] near = x > 0 && out[y * WIDE + x - 1] != null ? out[y * WIDE + x - 1]
                    : x < WIDE - 1 && out[y * WIDE + x + 1] != null ? out[y * WIDE + x + 1]
                    : y > 0 && out[(y - 1) * WIDE + x] != null ? out[(y - 1) * WIDE + x]
                    : y < DEEP - 1 && out[(y + 1) * WIDE + x] != null ? out[(y + 1) * WIDE + x] : null;
                if (near == null) continue;
                next[y * WIDE + x] = near;
                grew = true;
            }
            out = next;
        }
        return out;
    }

    private static NativeImage read(Identifier file) throws Exception {
        try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(file).open()) {
            return NativeImage.read(in);
        }
    }

    private static int pixel(NativeImage image, int x, int y) {
        x = Math.clamp(x, 0, image.getWidth() - 1);
        y = Math.clamp(y, 0, image.getHeight() - 1);
        //? if >=1.21.2 {
        return image.getPixel(x, y);
        //?} else
        /*return image.getPixelRGBA(x, y);*/
    }

    private static void put(NativeImage image, int x, int y, int a, int r, int g, int b) {
        //? if >=1.21.2 {
        image.setPixel(x, y, a << 24 | r << 16 | g << 8 | b);
        //?} else
        /*image.setPixelRGBA(x, y, a << 24 | b << 16 | g << 8 | r);*/
    }

    private static void register(Identifier id, NativeImage image) {
        var textures = Minecraft.getInstance().getTextureManager();
        //? if >=26.4 {
        /*TextureResources made = TextureResources.from2dImage(id::toString, image);
        image.close();
        HELD.add(made);
        textures.registerProvider(id, new ExternalTextureProvider(made));
        *///?} else if >=1.21.5 {
        textures.register(id, new DynamicTexture(id::toString, image));
        //?} else {
        /*textures.register(id, new DynamicTexture(image));
        *///?}
    }
}
