package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The previews of the world's rules: each moves by the numbers the rule sets. */
final class RuleScenes {
    private RuleScenes() {}

    /** Across the sky on the same slope: the faster the rule, the further in the same time. */
    static final class Speed extends Scene {
        @Override
        float period() {
            return 3000;
        }

        @Override
        int signature() {
            return WingingSettings.speedIndex(WingingSettings.rules());
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            double cruise = WingingSettings.SPEEDS[signature()];
            GlidePhysics.Tuning d = new GlidePhysics.Tuning();
            double glide = d.cruise / d.sink;
            for (int i = 0; i < 3; i++) shadow(g, 33 + i * 66, 138, 34);
            stage(g, (ps, out) -> {
                camera(ps, 99, 130, 14, 8);
                for (int i = -1; i <= 1; i++) pillar(ps, out, i * 4.7f - 0.5f, -0.5f, 1);
                double flown = Math.min(18, cruise * ms / 1000);
                double x = -8.3 + flown, y = 5.6 - flown / glide;
                player(ps, out, (float) x, (float) y, 0, -90, 1, 0, -6, ms, Float.NaN);
                double tail = cruise * 0.42;
                for (int i = 0; i < 3; i++) {
                    double up = 0.5 + i * 0.95, lag = i == 1 ? 1.6 : 1.0;
                    Path path = s -> new Vec3(x - lag - tail + s, y + up + (tail - s) / glide, 0.6);
                    stroke(ps, out, path, tail, tail, true, 1 / 16.0, 0.85, eye(8));
                }
            });
        }
    }

    /** A long flight and the glider's durability under it. */
    static final class Wear extends Scene {
        @Override
        float period() {
            return 4000;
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
            float bob = (float) Math.sin(ms / 2000 * Math.PI * 2);
            stage(g, (ps, out) -> {
                camera(ps, 99, 84, 20, 12);
                player(ps, out, 0, 0.12f * bob, 0, -55, 1, 5 * bob, 2, ms, Float.NaN);
                for (int i = 0; i < 4; i++) {
                    double y = i * 0.95 + 0.2, z = i % 2 == 0 ? -1.2 : 1.3;
                    Path path = s -> new Vec3(5.5 - s, y, z);
                    double head = ((ms / 2000 + i * 0.29) % 1) * 15;
                    stroke(ps, out, path, 11, head, true, 1 / 32.0, 0.7, eye(12));
                }
            });
            int scale = 2, x = ox + 99 - 18, y = oy + 94;
            g.recessed(x, y, 36, 36);
            g.pushScale(x + 2, y + 2, scale, scale);
            glider(g, x + 2, y + 2);
            if (signature() == 1) {
                // vanilla's durability bar, run down over a long flight and mended for the next
                float left = 1 - 0.85f * Math.min(ms, 3400) / 3400 + 0.85f * ease(ms, 3600, 400);
                g.rect(x + 4, y + 15, 13, 2, 0xFF000000);
                g.rect(x + 4, y + 15, Math.round(13 * left), 1, 0xFF000000 | Mth.hsvToRgb(left / 3, 1, 1));
            }
            g.pop();
        }
    }
}
