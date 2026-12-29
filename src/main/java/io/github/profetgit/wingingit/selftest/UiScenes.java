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
    private static final String[] KEYS = {"chase", "hint", "card", "widen", "lean", "wing", "sound", "speed", "wear"};
    private static Config before = new Config();

    private UiScenes() {}

    static void build(Script s, String only) {
        if (only.contains("films")) films(s, only);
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
                Config.get().rules.flight.cruise = 11;
                Config.save();
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .check("ui: an odd number shows as the nearest choice", mc -> setting(mc, "speed").get.get().equals(1) ? null : "speed " + setting(mc, "speed").get.get())
            .check("ui: opening the screen rewrites nothing", mc -> Config.get().rules.flight.cruise == 11 ? null : "cruise " + Config.get().rules.flight.cruise);
        reveal(s, "speed");
        s.run(mc -> click(mc, hub(mc).debugPoint("speed", 0.9f))).waitTicks(6)
            .check("ui: the choices wrote their numbers", mc -> Config.get().rules.flight.cruise != 11 ? null
                : "cruise " + Config.get().rules.flight.cruise)
            .check("ui: the glide stays as long", mc -> {
                double glide = Config.get().rules.flight.cruise / Config.get().rules.flight.sink;
                return Math.abs(glide - 10 / 0.6) < 0.1 ? null : "glide " + glide;
            })
            .run(mc -> click(mc, hub(mc).debugCancel()))
            .waitTicks(10)
            .check("ui: Cancel closes the screen", mc -> mc.gui.screen() instanceof ProfetSettingsScreen ? "still open" : null)
            .check("ui: Cancel restores the file's numbers", mc -> {
                JsonObject o = file();
                double cruise = o.getAsJsonObject("rules").getAsJsonObject("flight").get("cruise").getAsDouble();
                return cruise == 11 ? null : "cruise " + cruise;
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
                Config.get().rules.wear = false;
                Config.save();
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .run(mc -> hub(mc).debugScroll(0))
            .waitTicks(8)
            .run(mc -> click(mc, hub(mc).debugPreset(1)))
            .waitTicks(10)
            .check("ui: Quiet turns the view down", mc -> !Config.get().view.hint && !Config.get().view.landing ? null
                : "hint or card still on")
            .check("ui: Quiet leaves the world rules alone", mc -> !Config.get().rules.wear ? null : "wear is on");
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
                r.wear = false;
                WingingSettings.debugServer(r);
            })
            .run(UiScenes::open)
            .waitTicks(20)
            .check("ui: on a server the rules show its values", mc -> {
                String got = setting(mc, "speed").options[0] + " " + setting(mc, "wear").options[0];
                return got.equals("Fast Off") ? null : got;
            });
        for (String key : new String[] {"speed", "wear"}) {
            reveal(s, key);
            s.run(mc -> click(mc, hub(mc).debugPoint(key, 0.9f)))
                .waitTicks(3)
                .run(mc -> click(mc, hub(mc).debugPoint(key, 0.1f)))
                .waitTicks(3)
                .check("ui: " + key + " can't be changed on a server", mc -> !setting(mc, key).changed() && hub(mc).debugReset(key) == null
                    && Config.get().rules.flight.cruise == 10 && Config.get().rules.wear ? null : "changed");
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
            s.run(mc -> Preview.debugTime = t).waitTicks(3).until("the " + key + " film at " + t, 400, mc -> WingingSettings.debugSettled()).waitTicks(1);
            still(s, "ui-pv-" + key + "-" + label + "-" + t);
        }
    }

    /** Only the previews named in the scene (films-hint-chase; all without a name), at GUI scale 3, and each one moving. */
    private static void films(Script s, String only) {
        int[] scale = new int[1];
        s.run(mc -> {
            scale[0] = mc.options.guiScale().get();
            before = copy(Config.get());
            gui(mc, 3);
        });
        for (String key : KEYS) {
            if (java.util.Arrays.stream(KEYS).anyMatch(only::contains) && !only.contains(key)) continue;
            stills(s, key);
            live(s, key, "on", () -> {
                Config.get().view.chase = true;
                if (key.equals("widen") || key.equals("lean")) slide(key, 1);
            });
            if (key.equals("chase")) live(s, key, "off", () -> Config.get().view.chase = false);
        }
        s.run(mc -> {
            Preview.debugTime = -1;
            restore(before);
            mc.gui.setScreen(null);
            gui(mc, scale[0]);
        });
    }

    /** One round and a bit, picture by picture. */
    private static void live(Script s, String key, String label, Runnable set) {
        preview(s, key, "live" + label, set, 0);
        s.capture("ui-live-" + key + "-" + label, 310, 1000f / 60).until(key + " frames", 2400, mc -> !SelfTest.capturing()).waitTicks(2);
    }

    private static void stills(Script s, String key) {
        switch (key) {
            case "hint" -> {
                preview(s, key, "on", () -> {}, 900, 1450, 2000, 2300, 3400, 4700);
                preview(s, key, "off", () -> Config.get().view.hint = false, 1450);
            }
            case "chase" -> {
                preview(s, key, "on", () -> Config.get().view.chase = true, 300, 1300, 2600, 4300);
                preview(s, key, "off", () -> Config.get().view.chase = false, 2600);
            }
            case "card" -> {
                preview(s, key, "on", () -> {}, 60, 700, 2200, 4600);
                preview(s, key, "off", () -> Config.get().view.landing = false, 700);
            }
            case "speed" -> {
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    preview(s, key, "" + n, () -> setSpeed(n), 900);
                }
            }
            case "wear" -> {
                preview(s, key, "on", () -> {}, 200, 3700, 5000);
                preview(s, key, "off", () -> Config.get().rules.wear = false, 3700);
            }
            default -> {
                for (int v : new int[] {0, 50, 100}) preview(s, key, "" + v, () -> slide(key, v / 100.0), key.equals("widen") ? 3200 : key.equals("lean") ? 2500 : 700);
            }
        }
    }

    private static void slide(String key, double v) {
        Config.View view = Config.get().view;
        switch (key) {
            case "widen" -> view.widen = v;
            case "lean" -> view.lean = v;
            case "wing" -> view.wing = v;
            default -> view.sound = v;
        }
    }

    private static void previews(Script s) {
        for (String key : KEYS) stills(s, key);
        // the same screen at GUI scale 3
        s.run(mc -> gui(mc, Math.max(1, mc.getWindow().getWidth() / 640)));
        for (String key : KEYS) preview(s, key, "gs3", () -> {}, key.equals("hint") || key.equals("card") ? 2600 : 1500);
        // a moving stretch of some, on the live clock
        s.run(mc -> gui(mc, usual(mc)));
        for (String key : new String[] {"hint", "speed"}) {
            preview(s, key, "live", () -> {}, 0);
            s.run(mc -> Preview.debugTime = -1).waitTicks(10)
                .capture("ui-live-" + key, 90).until(key + " frames", 2400, mc -> !SelfTest.capturing()).waitTicks(2);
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
        for (String key : new String[] {"hint", "wear"}) {
            preview(s, key, "title", () -> {}, 2000);
            s.check("ui: the " + key + " preview works without a world", mc -> mc.level == null && key.equals(hub(mc).debugPreviewKind()) ? null
                : "preview " + hub(mc).debugPreviewKind());
        }
        s.run(mc -> mc.gui.setScreen(new TitleScreen()));
    }

    private static void setSpeed(int i) {
        double cruise = new double[] {8, 10, 13}[i];
        Config.get().rules.flight.cruise = cruise;
        Config.get().rules.flight.sink = cruise * 0.06;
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
        JsonObject o = file(), view = o.getAsJsonObject("view"), rules = o.getAsJsonObject("rules");
        Object shown = setting(mc, key).get.get();
        Object held = switch (key) {
            case "chase", "hint" -> view.get(key).getAsBoolean();
            case "card" -> view.get("landing").getAsBoolean();
            case "widen", "lean", "wing", "sound" -> (int) Math.round(view.get(key).getAsDouble() * 100);
            case "speed" -> rules.getAsJsonObject("flight").get("cruise").getAsDouble() == new double[] {8, 10, 13}[(int) shown] ? shown : "other";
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
