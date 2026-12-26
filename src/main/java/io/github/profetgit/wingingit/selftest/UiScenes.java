package io.github.profetgit.wingingit.selftest;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.profetgit.profetsettings.Preview;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.ProfetSettingsScreen;
import io.github.profetgit.profetsettings.Setting;
import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.settings.WingingSettings;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
//? if >=26.1 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?}

/** The settings screen: every control clicked, the file read back, and stills of every preview. */
final class UiScenes {
    private static final String[] KEYS = {"lines", "range", "hint", "card", "widen", "lean", "wing", "sound", "speed", "lift", "wind", "wear"};
    private static Config before = new Config();

    private UiScenes() {}

    static void build(Script s, String only) {
        if (!only.equals("all") && !only.contains("ui")) return;
        int[] scale = new int[1];
        s.run(mc -> {
                mc.gui.setScreen(null);
                scale[0] = mc.options.guiScale().get();
                gui(mc, usual(mc));
                before = copy(Config.get());
                defaults();
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .check("ui: every option is listed with words", mc -> {
                List<String> keys = new ArrayList<>();
                for (Setting o : hub(mc).debugSelected().all()) {
                    keys.add(o.key);
                    if (o.label.startsWith("wingingit.") || o.desc.startsWith("wingingit.")) return "untranslated " + o.key;
                    if (o.desc.startsWith("Format error")) return "bad format in " + o.key;
                    for (String name : o.options) if (name.startsWith("wingingit.")) return "untranslated choice of " + o.key;
                }
                return keys.equals(List.of(KEYS)) ? null : "keys " + keys;
            });
        for (String key : KEYS) control(s, key);
        cancel(s);
        presets(s);
        server(s);
        previews(s);
        title(s);
        s.run(mc -> {
            Preview.debugTime = -1;
            WingingSettings.debugServer(null);
            restore(before);
            gui(mc, scale[0]);
        });
    }

    private static void control(Script s, String key) {
        Object[] was = new Object[1];
        reveal(s, key);
        s.check("ui: hovering " + key + " shows its preview", mc -> key.equals(hub(mc).debugPreviewKind()) ? null : "preview " + hub(mc).debugPreviewKind())
            .run(mc -> {
                was[0] = setting(mc, key).get.get();
                click(mc, hub(mc).debugPoint(key, setting(mc, key).kind == Setting.Kind.RANGE ? 0.25f : 0.9f));
            })
            .waitTicks(6)
            .check("ui: a click changes " + key, mc -> setting(mc, key).get.get().equals(was[0]) ? "still " + was[0] : null)
            .check("ui: " + key + " is in the file", mc -> inFile(mc, key));
        s.run(mc -> click(mc, hub(mc).debugReset(key)))
            .waitTicks(6)
            .check("ui: reset puts " + key + " back", mc -> setting(mc, key).changed() ? "is " + setting(mc, key).get.get() : null)
            .check("ui: the reset of " + key + " is in the file", mc -> inFile(mc, key));
    }

    private static void cancel(Script s) {
        // numbers no choice stands for: Cancel must give them back as they were
        s.run(mc -> {
                mc.gui.setScreen(null);
                defaults();
                Config.get().lines.count = 8;
                Config.get().rules.flight.cruise = 11;
                Config.save();
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .check("ui: an odd number shows as the nearest choice", mc -> setting(mc, "lines").get.get().equals(1) ? null : "lines " + setting(mc, "lines").get.get())
            .check("ui: opening the screen rewrites nothing", mc -> Config.get().lines.count == 8 ? null : "count " + Config.get().lines.count);
        reveal(s, "lines");
        s.run(mc -> click(mc, hub(mc).debugPoint("lines", 0.9f))).waitTicks(6);
        reveal(s, "speed");
        s.run(mc -> click(mc, hub(mc).debugPoint("speed", 0.9f))).waitTicks(6)
            .check("ui: the choices wrote their numbers", mc -> Config.get().lines.count == 12 && Config.get().rules.flight.cruise != 11 ? null
                : "count " + Config.get().lines.count + " cruise " + Config.get().rules.flight.cruise)
            .check("ui: the glide stays 8 to 1", mc -> {
                double glide = Config.get().rules.flight.cruise / Config.get().rules.flight.sink;
                return Math.abs(glide - 10 / 1.2) < 0.1 ? null : "glide " + glide;
            })
            .run(mc -> click(mc, hub(mc).debugCancel()))
            .waitTicks(10)
            .check("ui: Cancel closes the screen", mc -> mc.gui.screen() instanceof ProfetSettingsScreen ? "still open" : null)
            .check("ui: Cancel restores the file's numbers", mc -> {
                JsonObject o = file();
                int count = o.getAsJsonObject("lines").get("count").getAsInt();
                double cruise = o.getAsJsonObject("rules").getAsJsonObject("flight").get("cruise").getAsDouble();
                return count == 8 && cruise == 11 ? null : "count " + count + " cruise " + cruise;
            });
        s.run(mc -> defaults()).run(UiScenes::open).waitTicks(20);
        reveal(s, "hint");
        s.run(mc -> click(mc, hub(mc).debugPoint("hint", -1))).waitTicks(6)
            .run(mc -> click(mc, hub(mc).debugDone()))
            .waitTicks(10)
            .check("ui: Done keeps the change", mc -> !(mc.gui.screen() instanceof ProfetSettingsScreen) && !Config.get().view.hint
                && !file().getAsJsonObject("view").get("hint").getAsBoolean() ? null : "hint " + Config.get().view.hint);
    }

    private static void presets(Script s) {
        s.run(mc -> {
                defaults();
                Config.get().rules.wind = 1.3;
                Config.save();
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .run(mc -> hub(mc).debugScroll(0))
            .waitTicks(8)
            .run(mc -> click(mc, hub(mc).debugPreset(1)))
            .waitTicks(10)
            .check("ui: Quiet turns the view down", mc -> Config.get().lines.count == 6 && !Config.get().view.hint && !Config.get().view.landing ? null
                : "count " + Config.get().lines.count)
            .check("ui: Quiet leaves the world rules alone", mc -> Config.get().rules.wind == 1.3 ? null : "wind " + Config.get().rules.wind);
        still(s, "ui-preset-quiet");
        s.run(mc -> click(mc, hub(mc).debugPreset(0)))
            .waitTicks(10)
            .check("ui: Default puts everything back", mc -> hub(mc).debugSelected().changedCount() == 0 ? null : hub(mc).debugSelected().changedCount() + " changed");
    }

    private static void server(Script s) {
        s.run(mc -> {
                mc.gui.setScreen(null);
                defaults();
                Config.Rules r = new Config.Rules();
                r.flight.cruise = 13;
                r.lift.ridge = 2.8;
                r.wind = 1.2;
                r.wear = false;
                WingingSettings.debugServer(r);
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .check("ui: on a server the rules show its values", mc -> {
                String got = setting(mc, "speed").options[0] + " " + setting(mc, "lift").options[0] + " " + setting(mc, "wind").options[0] + " "
                    + setting(mc, "wear").options[0];
                return got.equals("Fast Gentle 120% Off") ? null : got;
            });
        for (String key : new String[] {"speed", "lift", "wind", "wear"}) {
            reveal(s, key);
            s.run(mc -> click(mc, hub(mc).debugPoint(key, 0.9f)))
                .waitTicks(3)
                .run(mc -> click(mc, hub(mc).debugPoint(key, 0.1f)))
                .waitTicks(3)
                .check("ui: " + key + " can't be changed on a server", mc -> !setting(mc, key).changed() && hub(mc).debugReset(key) == null
                    && Config.get().rules.wind == 1 && Config.get().rules.flight.cruise == 10 && Config.get().rules.wear ? null : "changed");
        }
        still(s, "ui-server-rules");
        s.run(mc -> {
            WingingSettings.debugServer(null);
            mc.gui.setScreen(null);
        });
    }

    /** One value of one option, and the moments of its loop worth seeing. */
    private static void preview(Script s, String key, String label, Runnable set, int... times) {
        s.run(mc -> {
                mc.gui.setScreen(null);
                defaults();
                set.run();
                Preview.debugTime = times[0];
            })
            .run(UiScenes::open)
            .waitTicks(16);
        reveal(s, key);
        s.check("ui: " + key + " " + label + " is the preview on show", mc -> key.equals(hub(mc).debugPreviewKind()) ? null
            : "preview " + hub(mc).debugPreviewKind());
        for (int t : times) {
            s.run(mc -> Preview.debugTime = t).waitTicks(3);
            still(s, "ui-pv-" + key + "-" + label + "-" + t);
        }
    }

    private static void previews(Script s) {
        preview(s, "lines", "off", () -> Config.get().lines.count = 0, 1000);
        preview(s, "lines", "few", () -> Config.get().lines.count = 6, 1000);
        preview(s, "lines", "normal", () -> Config.get().lines.count = 12, 400, 1000, 1900);
        preview(s, "range", "near", () -> Config.get().lines.range = 28, 900);
        preview(s, "range", "normal", () -> Config.get().lines.range = 48, 900);
        preview(s, "range", "far", () -> Config.get().lines.range = 80, 400, 900);
        preview(s, "hint", "on", () -> {}, 200, 1000, 1700, 2500, 3400);
        preview(s, "hint", "off", () -> Config.get().view.hint = false, 2500);
        preview(s, "card", "on", () -> {}, 700, 1700, 2300, 3200, 4300);
        preview(s, "card", "off", () -> Config.get().view.landing = false, 3200);
        for (int v : new int[] {0, 50, 100}) {
            preview(s, "widen", "" + v, () -> Config.get().view.widen = v / 100.0, 1900);
            preview(s, "lean", "" + v, () -> Config.get().view.lean = v / 100.0, 700, 1900);
            preview(s, "wing", "" + v, () -> Config.get().view.wing = v / 100.0, 700);
            preview(s, "sound", "" + v, () -> Config.get().view.sound = v / 100.0, 700);
        }
        preview(s, "widen", "level", () -> {}, 100);
        for (int i = 0; i < 3; i++) {
            int n = i;
            preview(s, "speed", "" + i, () -> setSpeed(n), 900);
            preview(s, "lift", "" + i, () -> setLift(n), 1900);
        }
        for (int v : new int[] {50, 100, 150}) preview(s, "wind", "" + v, () -> Config.get().rules.wind = v / 100.0, 500, 2900);
        preview(s, "wear", "on", () -> {}, 200, 3000);
        preview(s, "wear", "off", () -> Config.get().rules.wear = false, 3000);
        // the same screen at GUI scale 3
        s.run(mc -> gui(mc, Math.max(1, mc.getWindow().getWidth() / 640)));
        for (String key : KEYS) preview(s, key, "gs3", () -> {}, key.equals("hint") || key.equals("card") ? 2600 : 1500);
        // a moving stretch of some, on the live clock
        s.run(mc -> gui(mc, usual(mc)));
        for (String key : new String[] {"lines", "hint", "speed", "lift"}) {
            preview(s, key, "live", () -> {}, 0);
            s.run(mc -> Preview.debugTime = -1).waitTicks(10)
                .capture("ui-live-" + key, 90).until(key + " frames", 1200, mc -> !SelfTest.capturing()).waitTicks(2);
        }
    }

    /** Opened from the title screen, before any world: no items and no player exist yet. */
    private static void title(Script s) {
        s.run(mc -> {
                mc.gui.setScreen(null);
                defaults();
                TestCompat.leaveWorld(mc);
            })
            .until("the title screen", 1200, mc -> mc.level == null && mc.getSingleplayerServer() == null)
            .waitTicks(20)
            .run(mc -> mc.gui.setScreen(new TitleScreen()));
        for (String key : new String[] {"hint", "wear", "lines"}) {
            preview(s, key, "title", () -> {}, 2000);
            s.check("ui: the " + key + " preview works without a world", mc -> mc.level == null && key.equals(hub(mc).debugPreviewKind()) ? null
                : "preview " + hub(mc).debugPreviewKind());
        }
        s.run(mc -> mc.gui.setScreen(new TitleScreen()));
    }

    private static void setSpeed(int i) {
        double cruise = new double[] {8, 10, 13}[i];
        Config.get().rules.flight.cruise = cruise;
        Config.get().rules.flight.sink = cruise * 0.12;
    }

    private static void setLift(int i) {
        double share = new double[] {0.7, 1, 1.4}[i];
        Config.get().rules.lift.ridge = 4 * share;
        Config.get().rules.lift.fire = 5.5 * share;
    }

    private static void open(Minecraft mc) {
        mc.gui.setScreen(ProfetSettings.screen(null, WingingIt.ID));
    }

    private static ProfetSettingsScreen hub(Minecraft mc) {
        if (mc.gui.screen() instanceof ProfetSettingsScreen screen) return screen;
        throw new IllegalStateException("the settings screen is not open");
    }

    private static Setting setting(Minecraft mc, String key) {
        return hub(mc).debugSelected().find(key);
    }

    private static void reveal(Script s, String key) {
        s.run(mc -> hub(mc).debugRevealRow(key))
            .waitTicks(20)
            .run(mc -> {
                // a slider has no centre of its own: ask for its middle
                int[] p = hub(mc).debugPoint(key, setting(mc, key).kind == Setting.Kind.RANGE ? 0.5f : -1);
                hub(mc).debugHover(p[0], p[1]);
            })
            .waitTicks(10);
    }

    private static void click(Minecraft mc, int[] at) {
        var screen = hub(mc);
        screen.debugHover(at[0], at[1]);
        //? if >=26.1 {
        var event = new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
        //?} else {
        /*screen.mouseClicked(at[0], at[1], InputConstants.MOUSE_BUTTON_LEFT);
        screen.mouseReleased(at[0], at[1], InputConstants.MOUSE_BUTTON_LEFT);
        *///?}
    }

    private static JsonObject file() {
        try {
            return JsonParser.parseString(Files.readString(FabricLoader.getInstance().getConfigDir().resolve(WingingIt.ID + ".json"))).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Null when the file holds what the screen shows for {@code key}. */
    private static String inFile(Minecraft mc, String key) {
        JsonObject o = file(), lines = o.getAsJsonObject("lines"), view = o.getAsJsonObject("view"), rules = o.getAsJsonObject("rules");
        Object shown = setting(mc, key).get.get();
        Object held = switch (key) {
            case "lines" -> lines.get("count").getAsInt() == new int[] {0, 6, 12}[(int) shown] ? shown : "count " + lines.get("count");
            case "range" -> lines.get("range").getAsDouble() == new double[] {28, 48, 80}[(int) shown] ? shown : "range " + lines.get("range");
            case "hint" -> view.get("hint").getAsBoolean();
            case "card" -> view.get("landing").getAsBoolean();
            case "widen", "lean", "wing", "sound" -> (int) Math.round(view.get(key).getAsDouble() * 100);
            case "speed" -> rules.getAsJsonObject("flight").get("cruise").getAsDouble() == new double[] {8, 10, 13}[(int) shown] ? shown : "other";
            case "lift" -> Math.abs(rules.getAsJsonObject("lift").get("fire").getAsDouble() - 5.5 * new double[] {0.7, 1, 1.4}[(int) shown]) < 0.01
                ? shown : "other";
            case "wind" -> (int) Math.round(rules.get("wind").getAsDouble() * 100);
            default -> rules.get("wear").getAsBoolean();
        };
        return shown.equals(held) ? null : "screen " + shown + ", file " + held;
    }

    private static Config copy(Config c) {
        Gson gson = new Gson();
        return gson.fromJson(gson.toJson(c), Config.class);
    }

    private static void defaults() {
        restore(new Config());
    }

    private static void restore(Config from) {
        Config c = Config.get(), fresh = copy(from);
        c.rules = fresh.rules;
        c.lines = fresh.lines;
        c.view = fresh.view;
        Config.save();
    }

    private static int usual(Minecraft mc) {
        return mc.getWindow().getWidth() >= 1600 ? 2 : 1;
    }

    private static void gui(Minecraft mc, int scale) {
        mc.options.guiScale().set(scale);
        mc.resizeGui();
    }

    private static void still(Script s, String name) {
        Scenarios.still(s, name);
    }
}
