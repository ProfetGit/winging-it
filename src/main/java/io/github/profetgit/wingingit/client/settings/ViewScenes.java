package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.profetsettings.Ctx;
import io.github.profetgit.profetsettings.Gfx;
import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.client.FirstPerson;
import io.github.profetgit.wingingit.client.FlightView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** The previews of what only this player sees and hears. */
final class ViewScenes {
    private ViewScenes() {}

    /** Wind streaming past a gliding player and up a cliff. */
    static final class Lines extends Scene {
        private static final double[] BASE = {4.0, 0.9, 5.7, 1.9, 4.9, 3.0, 6.6};
        private static final double[] DEPTH = {1.4, 1.8, -1.0, 1.2, 1.6, 2.0, -0.5};
        private static final double FROM = -7.2, LENGTH = 14.4;

        @Override
        float period() {
            return 2600;
        }

        @Override
        int signature() {
            return WingingSettings.countIndex(Config.get().lines.count);
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.lines") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            int strokes = new int[] {0, 2, 5}[signature()];
            shadow(g, 148, 138, 108);
            stage(g, (ps, out) -> {
                camera(ps, 99, 132, 14, 12);
                for (int x = 2; x < 6; x++) pillar(ps, out, x, -1, x == 2 ? 2 : x == 3 ? 3 : 4);
                float bob = (float) Math.sin(ms / period() * Math.PI * 2);
                player(ps, out, -3.3f, 3.5f + 0.2f * bob, 0, -90, 1, 0, 2 * bob, ms, Float.NaN);
                for (int i = 0; i < strokes; i++) {
                    double base = BASE[i], z = DEPTH[i];
                    Path path = s -> {
                        double x = FROM + s;
                        double climb = Math.clamp((x + 1.8) / 4.2, 0, 1);
                        climb = climb * climb * (3 - 2 * climb);
                        double over = Math.max(base + 0.8, 4.8 + base * 0.3);
                        return new Vec3(x, base + (over - base) * climb + 0.12 * Math.sin(x * 0.9 + base), z);
                    };
                    double head = ((ms / period() + i * 0.41) % 1) * (LENGTH + 6);
                    stroke(ps, out, path, LENGTH, head, false, 1 / 16.0 * 1.15, 0.92, eye(12));
                }
            });
        }
    }

    /** How far out the lines show: three marks at Near, Normal and Far. */
    static final class Range extends Scene {
        private static final float SIZE = 12, PLAYER = 17;

        @Override
        float period() {
            return 2000;
        }

        @Override
        int signature() {
            return WingingSettings.rangeIndex(Config.get().lines.range);
        }

        private static float pixelsAt(double blocks) {
            return PLAYER + (float) (blocks / 80 * 162);
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float reach = pixelsAt(WingingSettings.RANGES[signature()]);
            shadow(g, PLAYER, 122, 34);
            for (double d : WingingSettings.RANGES) shadow(g, pixelsAt(d), 122, 24);
            stage(g, (ps, out) -> {
                camera(ps, 0, 118, SIZE, 10);
                box(ps, out, block("grass_block_side"), GRASS, GRASS_TINT, FULL, PLAYER / SIZE - 1, -1, -0.5f, 2, 1, 1);
                player(ps, out, PLAYER / SIZE, 0, 0, -65, 0, 0, 0, ms, Float.NaN);
                int tall = 1;
                for (double d : WingingSettings.RANGES) {
                    float at = pixelsAt(d) / SIZE - 0.5f;
                    pillar(ps, out, at, -0.5f, tall++);
                }
                double from = PLAYER / SIZE + 1.2, length = reach / SIZE - from + 0.8;
                for (int i = 0; i < 3; i++) {
                    double y = 3 + i * 2.1, phase = i * 0.37;
                    Path path = s -> new Vec3(from + s, y + 0.15 * Math.sin((from + s) * 0.8 + y), 1.0);
                    for (int k = 0; k < 2; k++) {
                        double head = ((ms / period() + phase + k * 0.5) % 1) * (length + 3);
                        stroke(ps, out, path, length, head, true, 1 / 16.0 * 1.25, 0.92, eye(10));
                    }
                }
            });
        }
    }

    /** Where the hotbar sits in the scenes that show the game's own text above it. */
    private abstract static class Hud extends Scene {
        static final int BAR_X = 8, BAR_Y = 112;

        void hotbar(Gfx g) {
            int x = ox + BAR_X, y = oy + BAR_Y;
            g.sprite(Identifier.withDefaultNamespace("hud/hotbar"), x, y, 182, 22);
            g.sprite(Identifier.withDefaultNamespace("hud/hotbar_selection"), x - 1, y - 1, 24, 23);
            glider(g, x + 3, y + 3);
        }

        void line(Gfx g, String text, float alpha) {
            if (alpha < 0.05f) return;
            float was = g.alpha;
            g.alpha *= alpha;
            g.vanilla(text, ox + (W - g.vanillaWidth(text)) / 2, oy + BAR_Y - 13, 0xFFFFFFFF, true);
            g.alpha = was;
        }
    }

    /** The one-time tip, then the jump it asks for. */
    static final class Hint extends Hud {
        @Override
        float period() {
            return 4600;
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
            boolean jumping = ms >= 1400 && ms < 2000, second = ms >= 1900 && ms < 2050;
            shadow(g, 33, 102, 58);
            stage(g, (ps, out) -> {
                camera(ps, 0, 88, 13, 8);
                for (int x = 1; x < 4; x++) box(ps, out, block("grass_block_side"), GRASS, GRASS_TINT, FULL, x, -1, -0.5f, 1, 1, 1);
                float x, y, open = 0, nose = 0, walk = Float.NaN;
                if (ms < 600) {
                    // walks on from the left
                    x = -0.8f + 3.6f * ms / 600;
                    y = 0;
                    walk = x * 1.6f;
                } else if (ms < 1400) {
                    x = 2.8f;
                    y = 0;
                } else if (ms < 1900) {
                    float u = (ms - 1400) / 500;
                    x = 2.8f + 2.6f * u;
                    y = 2.0f * u * (1.7f - u);
                } else {
                    float u = (ms - 1900) / 1000;
                    x = 5.4f + 3.6f * u;
                    y = 1.4f - 0.35f * u;
                    open = ease(ms, 1900, 260);
                    nose = -4;
                }
                player(ps, out, x, y, 0, -90, open, 0, nose, ms, walk);
            });
            hotbar(g);
            if (signature() == 1) toast(g, Math.min(ease(ms, 300, 350), 1 - ease(ms, 3700, 400)));
            g.binding(Minecraft.getInstance().options.keyJump, ox + W - 30, oy + 86, c.sz.fs, jumping && ms < 1550 || second);
        }

        /** The tip as the game shows it, sliding in from the right. */
        private void toast(Gfx g, float in) {
            if (in <= 0) return;
            int x = ox + W - Math.round(160 * in), y = oy + 1;
            g.clip(ox, oy, W, 34);
            //? if >=1.20.2 {
            g.sprite(Identifier.withDefaultNamespace("toast/tutorial"), x, y, 160, 32);
            //?} else {
            /*g.blit(Identifier.withDefaultNamespace("textures/gui/toasts.png"), x, y, 0, 96, 160, 32, 256, 256);
            *///?}
            glider(g, x + 8, y + 8);
            g.vanilla(I18n.get("hint.wingingit.title"), x + 30, y + 7, 0xFF500050, false);
            g.vanilla(t("hint.text", Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage().getString()), x + 30, y + 18, 0xFF000000, false);
            g.unclip();
        }
    }

    /** A flight that ends on a ledge, and the distance it made. */
    static final class Card extends Hud {
        @Override
        float period() {
            return 4600;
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
            shadow(g, 127, 93, 110);
            stage(g, (ps, out) -> {
                camera(ps, 0, 77, 15, 8);
                for (int x = 6; x < 11; x++) box(ps, out, block("grass_block_side"), GRASS, GRASS_TINT, FULL, x, -1, -0.5f, 1, 1, 1);
                float x, y, open = 0, nose = 0, walk = Float.NaN;
                if (ms < 2200) {
                    float u = ms / 2200;
                    x = -1.0f + 8.4f * u;
                    y = 2.7f * (1 - u) * (1 - u * 0.35f);
                    open = 1;
                    nose = -10 + 22 * ease(ms, 1700, 450);
                } else {
                    // runs out the last of the speed, stands, walks off
                    float run = ease(ms, 2200, 500), away = Math.max(0, ms - 3900) / 700;
                    x = 7.4f + 1.1f * run + 6 * away;
                    y = 0;
                    open = 1 - ease(ms, 2200, 260);
                    walk = ms < 2700 || away > 0 ? x * 1.6f : Float.NaN;
                }
                player(ps, out, x, y, 0, -90, open, 0, nose, ms, walk);
            });
            hotbar(g);
            if (signature() == 1) line(g, I18n.get("card.wingingit.distance", 412) + "  §7" + I18n.get("card.wingingit.high", 38), Math.min(ease(ms, 2450, 200), 1 - ease(ms, 4100, 400)));
        }
    }

    /** The framed view out of your own eyes. */
    private abstract static class Eyes extends Scene {
        static final int X = 14, Y = 9, WIDE = 170, TALL = 108;

        void frame(Gfx g, Stage3d.Painter painter) {
            g.rect(ox + X - 2, oy + Y - 2, WIDE + 4, TALL + 4, 0xFF4A4A4F);
            g.rect(ox + X - 1, oy + Y - 1, WIDE + 2, TALL + 2, 0xFF08080A);
            g.g.fillGradient(ox + X, oy + Y, ox + X + WIDE, oy + Y + TALL, g.a(0xFF5F86C4), g.a(0xFFB4CDEB));
            Stage3d.submit(g, ox + X, oy + Y, WIDE, TALL, painter);
        }

        /** Country far below, sliding under you; {@code gone} blocks of it have passed. */
        static void country(PoseStack ps, SubmitNodeCollector out, float gone, float dim) {
            float shift = gone % 2;
            int first = (int) (gone / 2);
            for (int row = 0; row < 26; row++) {
                float z = -row * 2 + shift - 2;
                int cell = Math.floorMod(row + first, 14);
                for (int col = -13; col < 13; col++) {
                    int h = Math.floorMod(cell * 31 + col * 17 + cell * col * 7, 11);
                    float lit = (0.88f + h * 0.012f) * dim;
                    boolean cliff = (col == -7 || col == 6) && cell % 7 < 3;
                    float top = cliff ? -6 + (cell % 3) : -11;
                    // the far country pales into the sky
                    float haze = Math.clamp((row - 10) / 16f, 0, 1);
                    flatBox(ps, out, col * 2, -11, z, 2, top + 11, 2, lit, haze);
                }
            }
        }
    }

    /** A dive, and how far the view opens up in it. */
    static final class Widen extends Eyes {
        @Override
        float period() {
            return 3600;
        }

        @Override
        int signature() {
            return (int) Math.round(Config.get().view.widen * 100);
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.widen") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float dive = ease(ms, 500, 600) - ease(ms, 2700, 700);
            float fov = 70 * (1 + 0.16f * signature() / 100f * dive);
            frame(g, (ps, out) -> {
                Stage3d.perspective(ps, fov);
                ps.rotateDegrees(Axis.XP, 6 + 26 * dive);
                country(ps, out, ms / period() * 56, 1);
            });
            // the corners of the view without widening
            float inset = (float) (1 - Math.tan(Math.toRadians(35)) / Math.tan(Math.toRadians(fov / 2))) / 2;
            int dx = Math.round(inset * WIDE), dy = Math.round(inset * TALL);
            for (int i = 0; i < 4; i++) {
                int sx = (i & 1) == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
                int x = ox + X + ((i & 1) == 0 ? dx + 2 : WIDE - dx - 3), y = oy + Y + (i < 2 ? dy + 2 : TALL - dy - 3);
                g.rect(sx > 0 ? x : x - 11, y, 12, 1, 0xD0FFFFFF);
                g.rect(x, sy > 0 ? y : y - 11, 1, 12, 0xD0FFFFFF);
            }
        }
    }

    /** Two turns and a barrel roll, and how much of them the view goes along with. */
    static final class Lean extends Eyes {
        @Override
        float period() {
            return 5200;
        }

        @Override
        int signature() {
            return (int) Math.round(Config.get().view.lean * 100);
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.lean") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float share = signature() / 100f;
            float bank = 42 * (ease(ms, 200, 500) - 2 * ease(ms, 1500, 700) + ease(ms, 3000, 500));
            float t = Math.clamp((ms - 3800) / 750, 0, 1), spin = share > 0 ? 360 * t * t * t * (t * (t * 6 - 15) + 10) : 0;
            frame(g, (ps, out) -> {
                Stage3d.perspective(ps, 70);
                ps.pushPose();
                ps.rotateDegrees(Axis.ZP, FlightView.OWN * bank * share + spin);
                ps.rotateDegrees(Axis.XP, 12);
                country(ps, out, ms / period() * 56, 0.9f);
                ps.popPose();
                AvatarRenderState state = Stage3d.playerState();
                AvatarRenderer<?> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state);
                FirstPerson.draw(ps, out, state, r, still(1, bank, 0, 0), (float) Config.get().view.wing);
            });
        }
    }

    /** The camera leaving your eyes for a place behind you, and coming back. */
    static final class Chase extends Eyes {
        @Override
        float period() {
            return 4400;
        }

        @Override
        int signature() {
            return Config.get().view.chase ? 1 : 0;
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.chase") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float out = signature() * (ease(ms, 700, 900) - ease(ms, 3100, 800));
            frame(g, (ps, painter) -> {
                Stage3d.perspective(ps, 70);
                ps.pushPose();
                ps.rotateDegrees(Axis.XP, 12 + 8 * out);
                country(ps, painter, ms / period() * 56, 0.9f);
                ps.popPose();
                if (out > 0.02f) return;
                AvatarRenderState state = Stage3d.playerState();
                AvatarRenderer<?> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state);
                FirstPerson.draw(ps, painter, state, r, still(1, 0, 0, 0), (float) Config.get().view.wing);
            });
            if (out <= 0.02f) return;
            float size = 110 - 68 * out;
            stage(g, (ps, painter) -> {
                camera(ps, W / 2f, 52 + size * (1.9f - 0.9f * out), size, 16);
                player(ps, painter, 0, 0, 0, 180, 1, 0, 0, ms, Float.NaN);
            });
        }
    }

    /** As much of the wing and your hands as the slider lets in. */
    static final class Wing extends Eyes {
        @Override
        float period() {
            return 3000;
        }

        @Override
        int signature() {
            return (int) Math.round(Config.get().view.wing * 100);
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.wing") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float share = signature() / 100f, turn = (float) (ms / period() * Math.PI * 2);
            frame(g, (ps, out) -> {
                Stage3d.perspective(ps, 70);
                ps.pushPose();
                ps.rotateDegrees(Axis.XP, 8);
                country(ps, out, ms / period() * 28, 0.8f);
                ps.popPose();
                AvatarRenderState state = Stage3d.playerState();
                AvatarRenderer<?> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(state);
                FirstPerson.draw(ps, out, state, r, still(1, -5 * (float) Math.sin(turn), 0, 0), share);
            });
        }
    }

    /** Sound leaving the cloth: more and wider rings the louder it is. */
    static final class Sound extends Scene {
        @Override
        float period() {
            return 2400;
        }

        @Override
        int signature() {
            return (int) Math.round(Config.get().view.sound * 100);
        }

        @Override
        String off() {
            return signature() == 0 ? t("off.sound") : null;
        }

        @Override
        void draw(Gfx g, Ctx c, float ms) {
            float loud = signature() / 100f;
            float bob = (float) Math.sin(ms / period() * Math.PI * 2);
            stage(g, (ps, out) -> {
                camera(ps, 99, 116, 25, 12);
                player(ps, out, 0, 0.1f * bob, 0, 0, 1, 7 * bob, 0, ms, Float.NaN);
            });
            if (loud <= 0) return;
            int rings = 1 + (int) Math.ceil(loud * 4);
            float cy = oy + 66 - 2.5f * bob;
            for (int i = 0; i < rings; i++) {
                float p = (ms / 1200 + (float) i / rings) % 1;
                float radius = 40 + p * (14 + 40 * loud);
                int alpha = (int) (255 * (0.35f + 0.65f * loud) * Math.min(1, p * 6) * (1 - p));
                float half = 0.25f + 0.4f * loud;
                for (float a = -half; a <= half; a += 2 / radius) {
                    float x = (float) Math.cos(a) * radius, y = (float) Math.sin(a) * radius;
                    int px = Math.round(x), py = Math.round(cy + y);
                    g.rect(ox + 99 + px, py, 2, 2, alpha << 24 | 0xF2EBDD);
                    g.rect(ox + 97 - px, py, 2, 2, alpha << 24 | 0xF2EBDD);
                }
            }
        }
    }
}
