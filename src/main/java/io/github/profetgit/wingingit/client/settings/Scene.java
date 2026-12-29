package io.github.profetgit.wingingit.client.settings;

import com.google.gson.JsonParser;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.Rows;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.item.GliderItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;

/**
 * What the previews share: a film that fills the box, whatever the setting changes drawn live on top of it in step with
 * the picture on show, and the one line that says an option is off. The films come from {@code dev/preview}.
 */
abstract class Scene extends Preview {
    static final int W = 198, H = 150;
    /** The size of a film that just fills the box (dev/preview/pack.py). */
    static final int FILM_W = 592, FILM_H = 448;
    /** The wing's own picture with its room at the top and sides, and how two rounds of a film join: pictures it takes, dark between them. */
    private static final int WING_W = 688, WING_H = 208, WING_ROOM = 48, SEAM = 18, GAP = 8;
    private static final Identifier GLOW = WingingIt.id("textures/gui/preview/glow.png");
    private static final Identifier ICON = WingingIt.id("textures/item/glider.png"), ICON_STRAPS = WingingIt.id("textures/item/glider_overlay.png");

    /** The box, set each frame. */
    int x, y, w, h;

    static String t(String key, Object... args) {
        return I18n.get("wingingit.preview." + key, args);
    }

    /** Which film runs now. */
    abstract String film();

    /** Changes when the film should start over. */
    int signature() {
        return 0;
    }

    /** The line along the bottom while the option is off, else null. */
    String off() {
        return null;
    }

    /** Picture {@code at} of the film. */
    void picture(Gfx g, Film film, int at) {
        film(g, film, 1, 0, 0);
    }

    /** On top of the film, {@code ms} into it. */
    void draw(Gfx g, Ctx c, float ms) {}

    @Override
    public void render(Gfx g, Ctx c, int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        g.blit(GLOW, x + (w - W) / 2, y + (h - H) / 2, 0, 0, W, H, W * 2, H * 2, W * 2, H * 2);
        Film film = Film.of(film(), false);
        int n = film.frames();
        int at = n == 0 ? -1 : film.show(Math.min(n - 1, (int) (clock(c, signature(), n * 1000f / Film.FPS) * Film.FPS / 1000)));
        if (at < 0) return;
        picture(g, film, at);
        draw(g, c, at * 1000f / Film.FPS);
        String off = off();
        if (off == null) return;
        List<String> lines = Rows.wrap(g, off, w - 8, 2);
        int top = y + h - 3 - lines.size() * 10;
        g.rect(x, top - 3, w, y + h - top + 3, 0xC818191B);
        for (int i = 0; i < lines.size(); i++) g.vanilla(lines.get(i), x + (w - g.vanillaWidth(lines.get(i))) / 2, top + i * 10 + 1, 0xFFF0A566, true);
    }

    /**
     * Fills the box with a film: {@code zoom} 1 just covers it, {@code turn} in radians, {@code up} moves it up by that share of
     * its height.
     */
    void film(Gfx g, Film film, float zoom, float turn, float up) {
        film(g, film, film.width(), film.height(), zoom, turn, up);
    }

    /** The same for a film with room around: the middle, {@code inW} x {@code inH}, is what covers the box. */
    void film(Gfx g, Film film, int inW, int inH, float zoom, float turn, float up) {
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale(), k = Math.max(w / (float) inW, h / (float) inH);
        // close to its own size it is shown pixel for pixel: stretched by half a percent it only gets blurry
        if (Math.abs(k * scale - 1) < 0.02f) k = 1 / scale;
        k *= zoom;
        int fw = film.width(), fh = film.height();
        float cx = x + w / 2f, cy = y + h / 2f - up * inH * k;
        if (turn == 0) {
            cx = Math.round((cx - fw * k / 2) * scale) / scale + fw * k / 2;
            cy = Math.round((cy - fh * k / 2) * scale) / scale + fh * k / 2;
        }
        g.push();
        g.translate(cx, cy);
        if (turn != 0) g.rotate(turn);
        g.scale(k, k);
        g.translate(-fw / 2f, -fh / 2f);
        g.blit(film.texture(), 0, 0, 0, 0, fw, fh, fw, fh);
        g.pop();
    }

    /**
     * The wing over a film taken out of your own eyes, lying as it lay in the game at picture {@code at}: one picture moved
     * about, {@code up} higher by that share of the box's height. Where the next round of the film ({@code wide} pixels) slides
     * in, its wing comes along.
     */
    void wing(Gfx g, String name, int at, int frames, int wide, float up) {
        float k = Math.max(w / (float) FILM_W, h / (float) FILM_H);
        int i = at - (frames - SEAM);
        float q = i < 0 ? 0 : (i + 1) / (SEAM + 1f), gone = (wide + GAP) * q * q * (3 - 2 * q);
        wing(g, name, at, k, -gone, wide, up);
        if (i >= 0) wing(g, name, frames + i, k, wide + GAP - gone, wide, up);
    }

    private void wing(Gfx g, String name, int at, float k, float shift, int wide, float up) {
        int from = Math.max(x, (int) (x + w / 2f + (shift - wide / 2f) * k)), to = Math.min(x + w, (int) (x + w / 2f + (shift + wide / 2f) * k));
        if (from >= to) return;
        g.clip(from, y, to - from, h);
        g.push();
        g.translate(x + w / 2f + (shift + note(name, "along", at)) * k, y + h / 2f + (note(name, "down", at) - (0.5f + up) * FILM_H) * k);
        g.rotate(note(name, "turn", at));
        g.scale(k * note(name, "size", at), k * note(name, "size", at));
        g.translate(-WING_W / 2f, -WING_ROOM);
        g.blit(WingingIt.id("film/" + name + ".png"), 0, 0, 0, 0, WING_W, WING_H, WING_W, WING_H);
        g.pop();
        g.unclip();
    }

    private static final Map<String, Map<String, float[]>> NOTES = new HashMap<>();

    /** One number per picture, kept beside the film: {@code {"bank":[…]}}. */
    static float note(String film, String what, int at) {
        float[] v = NOTES.computeIfAbsent(film, n -> {
            Map<String, float[]> all = new HashMap<>();
            try (var in = Minecraft.getInstance().getResourceManager().openAsReader(WingingIt.id("film/" + n + ".json"))) {
                for (var e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
                    var list = e.getValue().getAsJsonArray();
                    float[] out = new float[list.size()];
                    for (int i = 0; i < out.length; i++) out[i] = list.get(i).getAsFloat();
                    all.put(e.getKey(), out);
                }
            } catch (Exception e) {
                WingingIt.LOG.warn("The notes of the preview film {} can't be read", n, e);
            }
            return all;
        }).get(what);
        return v != null && at < v.length ? v[at] : 0;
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
}
