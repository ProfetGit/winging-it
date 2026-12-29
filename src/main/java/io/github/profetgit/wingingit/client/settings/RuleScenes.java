package io.github.profetgit.wingingit.client.settings;

import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import net.minecraft.util.Mth;

/** The previews of the world's rules. */
final class RuleScenes {
    private RuleScenes() {}

    /** The ground going by below, filmed at each of the three speeds. */
    static final class Speed extends Scene {
        @Override
        String film() {
            return "speed" + signature();
        }

        @Override
        int signature() {
            return WingingSettings.speedIndex(WingingSettings.rules());
        }
    }

    /** One flight after another wears the cloth out, or doesn't. */
    static final class Wear extends Scene {
        /** When the film's cloth tears; the next round starts with a mended one (dev/preview/pack.py). */
        private static final float TORN = 4000;

        @Override
        String film() {
            return signature() == 1 ? "worn" : "wear";
        }

        @Override
        int signature() {
            return WingingSettings.rules().wear ? 1 : 0;
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.wear") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            int left = x + w - 42, top = y + h - (off() == null ? 42 : 56);
            g.recessed(left, top, 36, 36);
            g.pushScale(left + 2, top + 2, 2, 2);
            glider(g, left + 2, top + 2);
            if (signature() == 1) {
                // the game's own bar, run down over a long flight and mended for the next
                float whole = ms < TORN ? 1 - ms / TORN : 0;
                g.rect(left + 4, top + 15, 13, 2, 0xFF000000);
                g.rect(left + 4, top + 15, Math.round(13 * whole), 1, 0xFF000000 | Mth.hsvToRgb(whole / 3, 1, 1));
            }
            g.pop();
        }
    }
}
