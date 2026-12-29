package io.github.profetgit.wingingit.client.settings;

import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.FlightView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;

/** The previews of what only this player sees and hears. */
final class ViewScenes {
    private ViewScenes() {}

    /** The one-time tip at an edge, and the jump it asks for. */
    static final class Hint extends Scene {
        /** When the film's hero hops off and when the wing opens (dev/preview/shots/hint.py). */
        private static final float HOP = 1420, OPEN = 1780, NEXT = 4560;

        @Override
        String film() {
            return "hint";
        }

        @Override
        int signature() {
            return Config.get().view.hint ? 1 : 0;
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.hint") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            var jump = Minecraft.getInstance().options.keyJump;
            g.binding(jump, x + w - 28, y + h - (off() == null ? 20 : 34), c.sz.fs, ms >= HOP && ms < HOP + 140 || ms >= OPEN && ms < OPEN + 160);
            // it comes as he folds the wing, over the loop's seam, and goes as the next one opens
            float in = signature() * Math.max(ease(ms, NEXT, 350), 1 - ease(ms, OPEN + 60, 300));
            if (in <= 0) return;
            // the tip as the game shows it, sliding in from the right
            int left = x + w - Math.round(160 * in);
            g.nextStratum();
            //? if >=1.20.2 {
            g.sprite(Identifier.withDefaultNamespace("toast/tutorial"), left, y, 160, 32);
            //?} else {
            /*g.blit(Identifier.withDefaultNamespace("textures/gui/toasts.png"), left, y, 0, 96, 160, 32, 256, 256);
            *///?}
            glider(g, left + 8, y + 8);
            g.vanilla(I18n.get("hint.wingingit.title"), left + 30, y + 7, 0xFF500050, false);
            g.vanilla(t("hint.text", jump.getTranslatedKeyMessage().getString()), left + 30, y + 18, 0xFF000000, false);
        }
    }

    /** The same flight, seen from behind or through your own eyes. */
    static final class Chase extends Scene {
        @Override
        String film() {
            return Config.get().view.chase ? "chase" : "eyes";
        }

        @Override
        int signature() {
            return Config.get().view.chase ? 1 : 0;
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.chase") : null;
        }
    }

    /** A landing, and the line that tells how far it was. */
    static final class Card extends Scene {
        /** The film starts as he touches down (dev/preview/shots/card.py). */
        private static final float IN = 120, GONE = 1500;

        @Override
        String film() {
            return "card";
        }

        @Override
        int signature() {
            return Config.get().view.landing ? 1 : 0;
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.card") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            int bar = x + (w - 182) / 2, top = y + h - (off() == null ? 24 : 38);
            //? if >=1.20.2 {
            g.sprite(Identifier.withDefaultNamespace("hud/hotbar"), bar, top, 182, 22);
            g.sprite(Identifier.withDefaultNamespace("hud/hotbar_selection"), bar - 1, top - 1, 24, 23);
            //?} else {
            /*g.blit(Identifier.withDefaultNamespace("textures/gui/widgets.png"), bar, top, 0, 0, 182, 22, 256, 256);
            g.blit(Identifier.withDefaultNamespace("textures/gui/widgets.png"), bar - 1, top - 1, 0, 22, 24, 23, 256, 256);
            *///?}
            glider(g, bar + 3, top + 3);
            float in = signature() * Math.min(ease(ms, IN, 200), 1 - ease(ms, GONE, 350));
            if (in < 0.03f) return;
            String line = I18n.get("card.wingingit.distance", 412) + "  §7" + I18n.get("card.wingingit.high", 38);
            g.vanilla(line, x + (w - g.vanillaWidth(line)) / 2, top - 14, (int) (255 * in) << 24 | 0xFFFFFF, true);
        }
    }

    /** A dive over the lake, and how far the view opens up in it. */
    static final class Widen extends Scene {
        @Override
        String film() {
            return "widen";
        }

        @Override
        String off() {
            return Config.get().view.widen <= 0 ? t("off.widen") : null;
        }

        /** Filmed at the widest: less of it is the middle of the picture. */
        @Override
        void picture(Gfx g, Film film, int at) {
            float full = note("widen", "fov", at), share = (float) Config.get().view.widen, fov = 70 + (full - 70) * share;
            film(g, film, half(full) / half(fov), 0, 0);
        }

        private static float half(float fov) {
            return (float) Math.tan(Math.toRadians(fov / 2));
        }
    }

    /** Left and right along the cliff, and how much of it the view goes along with. */
    static final class Lean extends Scene {
        @Override
        String film() {
            return "lean";
        }

        @Override
        String off() {
            return Config.get().view.lean <= 0 ? t("off.lean") : null;
        }

        @Override
        void picture(Gfx g, Film film, int at) {
            film(g, film, FILM_W, FILM_H, 1, (float) -Math.toRadians(note("lean", "bank", at) * FlightView.OWN * Config.get().view.lean), 0);
            wing(g, "leanwing", at, film.frames(), film.width(), 0);
        }
    }

    /** As much of the wing and your hands as the slider lets in. */
    static final class Wing extends Scene {
        /** What FirstPerson lifts it by at 0, in heights of the picture as far off as the bar is. */
        private static final float LIFT = 0.45f / (2 * 1.1f * 0.7002f);

        @Override
        String film() {
            return "wing";
        }

        @Override
        String off() {
            return Config.get().view.wing <= 0 ? t("off.wing") : null;
        }

        @Override
        void picture(Gfx g, Film film, int at) {
            super.picture(g, film, at);
            float share = (float) Config.get().view.wing;
            if (share > 0) wing(g, "wingwing", at, film.frames(), film.width(), LIFT * (1 - share));
        }
    }

    /** Sound leaving the cloth: more and wider rings the louder it is. */
    static final class Sound extends Scene {
        @Override
        String film() {
            return "sound";
        }

        @Override
        String off() {
            return Config.get().view.sound <= 0 ? t("off.sound") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float loud = (float) Config.get().view.sound;
            if (loud <= 0) return;
            int rings = 1 + (int) Math.ceil(loud * 3);
            float half = 0.22f + 0.33f * loud;
            int cx = x + w / 2, cy = y + 40;
            for (int i = 0; i < rings; i++) {
                float p = (ms / 1500 + (float) i / rings) % 1, radius = 68 + p * (6 + 24 * loud);
                int alpha = (int) (255 * (0.35f + 0.65f * loud) * Math.min(1, p * 6) * (1 - p));
                if (alpha < 4) continue;
                int last = Integer.MIN_VALUE;
                for (float a = -half; a <= half; a += 1 / radius) {
                    int py = Math.round((float) Math.sin(a) * radius / 2) * 2, px = Math.round((float) Math.cos(a) * radius / 2) * 2;
                    if (py == last) continue;
                    last = py;
                    g.rect(cx + px, cy + py, 2, 2, alpha << 24 | 0xF2EBDD);
                    g.rect(cx - px - 2, cy + py, 2, 2, alpha << 24 | 0xF2EBDD);
                }
            }
        }
    }
}
