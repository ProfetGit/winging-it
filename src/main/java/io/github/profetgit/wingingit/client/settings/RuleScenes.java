package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.Draw;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.wind.Lift;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The previews of the world's rules: each moves by the numbers the rule sets. */
final class RuleScenes {
    private RuleScenes() {}

    /** The wind's usual strength, blocks per second. */
    private static final double BREEZE = 6;

    private static void grass(PoseStack ps, SubmitNodeCollector out, float x, float y) {
        box(ps, out, Scene.block("grass_block_side"), Scene.GRASS, Scene.GRASS_TINT, Scene.FULL, x, y, -0.5f, 1, 1, 1);
    }

    private static void box(PoseStack ps, SubmitNodeCollector out, Identifier side, Identifier top, int tint, int light,
                            float x, float y, float z, float w, float h, float d) {
        Scene.box(ps, out, side, top, tint, light, x, y, z, w, h, d);
    }

    private static void campfire(PoseStack ps, SubmitNodeCollector out, float x, float y, float ms) {
        Identifier log = Scene.block("campfire_log"), stone = Scene.block("cobblestone");
        box(ps, out, log, log, -1, Scene.FULL, x - 0.45f, y, -0.3f, 0.9f, 0.2f, 0.2f);
        box(ps, out, log, log, -1, Scene.FULL, x - 0.45f, y, 0.1f, 0.9f, 0.2f, 0.2f);
        box(ps, out, log, log, -1, Scene.FULL, x - 0.3f, y + 0.18f, -0.45f, 0.2f, 0.2f, 0.9f);
        box(ps, out, log, log, -1, Scene.FULL, x + 0.1f, y + 0.18f, -0.45f, 0.2f, 0.2f, 0.9f);
        box(ps, out, stone, stone, -1, Scene.FULL, x - 0.15f, y, -0.1f, 0.3f, 0.12f, 0.2f);
        // the game's own flame: eight frames of one strip
        float v0 = (int) (ms / 100) % 8 / 8f, v1 = v0 + 0.125f;
        new Draw(ps, out).cutout(Scene.block("campfire_fire"), q -> {
            for (int i = 0; i < 2; i++) {
                float dx = 0.5f, dz = i == 0 ? 0.35f : -0.35f, low = y + 0.1f, high = y + 1.1f;
                q.corner(x - dx, high, -dz, 0, v0, -1, Scene.FULL, 0, 1, 0);
                q.corner(x - dx, low, -dz, 0, v1, -1, Scene.FULL, 0, 1, 0);
                q.corner(x + dx, low, dz, 1, v1, -1, Scene.FULL, 0, 1, 0);
                q.corner(x + dx, high, dz, 1, v0, -1, Scene.FULL, 0, 1, 0);
            }
        });
    }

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
                    stroke(ps, out, path, tail, tail, true, 1 / 16.0, 0.85, (int) (ms / 200) + i, eye(8));
                }
            });
        }
    }

    /** A campfire and the player climbing its warm air. */
    static final class Thermal extends Scene {
        @Override
        float period() {
            return 3200;
        }

        @Override
        int signature() {
            return WingingSettings.liftIndex(WingingSettings.rules());
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            Lift.Tuning lift = new Lift.Tuning();
            GlidePhysics.Tuning flight = new GlidePhysics.Tuning();
            double rise = lift.fire * WingingSettings.LIFTS[signature()];
            float climbing = Math.min(ms, 1700) / 1000, back = ease(ms, 2300, 900);
            float up = (float) (2.2 + (rise - flight.sink) * climbing * (1 - back));
            double angle = ms / period() * Math.PI * 2;
            shadow(g, 99, 143, 56);
            stage(g, (ps, out) -> {
                camera(ps, 99, 136, 8, 12);
                grass(ps, out, -0.5f, -1);
                campfire(ps, out, 0, 0, ms);
                player(ps, out, (float) (Math.cos(angle) * 2.2), up, (float) (Math.sin(angle) * 1.5), (float) Math.toDegrees(angle), 1,
                    14, 4, ms, Float.NaN);
                for (int i = 0; i < 7; i++) {
                    double start = i * 0.9, radius = 2.6 + 0.3 * (i % 2);
                    Path path = s -> {
                        double turn = start + s / radius * 0.9, high = 1.2 + s * 0.55;
                        return new Vec3(Math.cos(turn) * (radius + high * 0.03), high, Math.sin(turn) * radius * 0.7);
                    };
                    double length = 22, head = ((ms / period() * Math.max(1, Math.round(rise * 0.4)) + i / 7.0) % 1) * (length + 4);
                    stroke(ps, out, path, length, head, true, 1 / 16.0 * 1.6, 0.55 + 0.4 * signature() / 2.0, (int) (ms / 250) + i, eye(12));
                }
            });
        }
    }

    /** Hanging in the wind over a campfire: how far it carries you off. */
    static final class Blow extends Scene {
        @Override
        float period() {
            return 3800;
        }

        @Override
        int signature() {
            return WingingSettings.windPercent(WingingSettings.rules());
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            double strength = BREEZE * signature() / 100.0, drift = strength * 0.25;
            double carried = drift * Math.min(ms, 3000) / 1000 * (1 - ease(ms, 3000, 800));
            // lines go by a whole number of times in one loop
            int rounds = Math.max(2, (int) Math.round((4 + strength * 0.9) * period() / 1000 / 18));
            shadow(g, 36, 142, 46);
            stage(g, (ps, out) -> {
                camera(ps, 99, 134, 14, 10);
                grass(ps, out, -5f, -1);
                campfire(ps, out, -4.5f, 0, ms);
                double lean = Math.min(0.12, strength * 0.012);
                for (int i = 0; i < 3; i++) {
                    double start = i * 2.1;
                    Path smoke = s -> new Vec3(-4.5 + Math.cos(start + s * 1.1) * 0.6 + lean * s * 3, 0.8 + s, Math.sin(start + s * 1.1) * 0.6);
                    double head = ((ms / period() * 3 + i / 3.0) % 1) * 6;
                    stroke(ps, out, smoke, 4, head, true, 1 / 16.0, 0.8, (int) (ms / 250) + i, eye(10));
                }
                player(ps, out, (float) (-4.5 + carried), 4.6f, 0, 90, 1, 0, 0, ms, Float.NaN);
                for (int i = 0; i < 5; i++) {
                    double y = 1.8 + i * 1.55, z = i % 2 == 0 ? -1.2 : 1.2;
                    Path path = s -> new Vec3(-8 + s, y + 0.2 * Math.sin(s * 0.7 + y), z);
                    double length = 16, head = ((ms / period() * rounds + i * 0.43) % 1) * (length + 6);
                    stroke(ps, out, path, length, head, false, 1 / 16.0, 0.5 + 0.45 * (signature() - 50) / 100.0, (int) (ms / 250) + i, eye(10));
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
                    stroke(ps, out, path, 11, head, true, 1 / 32.0, 0.7, (int) (ms / 250) + i, eye(12));
                }
            });
            int scale = 2, x = ox + 99 - 18, y = oy + 94;
            g.recessed(x, y, 36, 36);
            g.pushScale(x + 2, y + 2, scale, scale);
            if (Minecraft.getInstance().level != null) g.item(new ItemStack(WingingIt.GLIDER), x + 2, y + 2);
            else Stage3d.submit(g, x + 2, y + 2, 16, 16, (ps, out) -> {
                camera(ps, 8, 11, 5, 40);
                ps.rotateDegrees(Axis.YP, 35);
                wing(ps, out, 1);
            });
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
