package io.github.profetgit.wingingit.client.settings;

import io.github.profetgit.profetsettings.ModDef;
import io.github.profetgit.profetsettings.ProfetSettings;
import io.github.profetgit.profetsettings.Setting;
import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.client.ClientSky;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import java.util.AbstractMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import org.jspecify.annotations.Nullable;

/**
 * Winging It's page on the shared Profet screen. The "what you see" rows are this player's own; the world rules are the
 * server's, so on someone else's server each of them shows the server's value as its only choice.
 */
public final class WingingSettings {
    static final double[] SPEEDS = {8, 10, 13};

    /** Tests: rules as a server would have sent them. */
    private static Config.@Nullable Rules testServer;

    private WingingSettings() {}

    public static void register() {
        ProfetSettings.register(WingingIt.ID, WingingSettings::create);
    }

    public static void debugServer(Config.@Nullable Rules rules) {
        testServer = rules;
    }

    /** Tests: the preview shows the moment it was asked for. */
    public static boolean debugSettled() {
        return Film.settled();
    }

    private static boolean remote() {
        Minecraft mc = Minecraft.getInstance();
        return testServer != null || mc.level != null && mc.getSingleplayerServer() == null;
    }

    /** The rules that fly here: the server's when it is someone else's, else your own file. Null: the server has no mod. */
    private static Config.@Nullable Rules serverRules() {
        if (testServer != null) return testServer;
        return ClientSky.known() ? ClientSky.of(Minecraft.getInstance().level).rules() : null;
    }

    static Config.Rules rules() {
        Config.Rules r = remote() ? serverRules() : null;
        return r != null ? r : Config.get().rules;
    }

    static int nearest(double[] among, double value) {
        int best = 0;
        for (int i = 1; i < among.length; i++) if (Math.abs(among[i] - value) < Math.abs(among[best] - value)) best = i;
        return best;
    }

    static int speedIndex(Config.Rules r) {
        return nearest(SPEEDS, r.flight.cruise);
    }

    static void setSpeed(Config.Rules r, int i) {
        GlidePhysics.Tuning d = new GlidePhysics.Tuning();
        r.flight.cruise = SPEEDS[i];
        r.flight.sink = Math.round(d.sink * SPEEDS[i] / d.cruise * 100) / 100.0;
    }

    private static String t(String key, Object... args) {
        return I18n.get("wingingit." + key, args);
    }

    private static String[] names(String... keys) {
        String[] out = new String[keys.length];
        for (int i = 0; i < keys.length; i++) out[i] = t("option." + keys[i]);
        return out;
    }

    private static Setting choice(String key, String[] options, Supplier<Integer> get, IntConsumer set, int def) {
        return Setting.choice(key, t("setting." + key), t("setting." + key + ".desc"), options, get, set::accept, def).preview(key);
    }

    private static Setting bool(String key, Supplier<Boolean> get, Consumer<Boolean> set, boolean def) {
        return Setting.bool(key, t("setting." + key), t("setting." + key + ".desc"), get, set, def).preview(key);
    }

    private static Setting percent(String key, int min, int max, Supplier<Integer> get, IntConsumer set, int def) {
        return Setting.range(key, t("setting." + key), t("setting." + key + ".desc"), min, max, get, set::accept, def).format(v -> v + "%").preview(key);
    }

    private static Setting view(String key, Function<Config.View, Double> get, java.util.function.ObjDoubleConsumer<Config.View> set) {
        return percent(key, 0, 100, () -> (int) Math.round(get.apply(Config.get().view) * 100), v -> set.accept(Config.get().view, v / 100.0),
            (int) Math.round(get.apply(new Config.View()) * 100));
    }

    public static ModDef create() {
        ModDef m = new ModDef(WingingIt.ID, "Winging It", "Winging It", ProfetSettings.modVersion(WingingIt.ID), t("tagline"),
            icon());
        m.onChange = Config::save;
        m.snapshot = WingingSettings::snapshot;

        Config.View view = new Config.View();
        m.group(t("group.view"),
            bool("chase", () -> Config.get().view.chase, v -> Config.get().view.chase = v, view.chase),
            bool("hint", () -> Config.get().view.hint, v -> Config.get().view.hint = v, view.hint),
            bool("card", () -> Config.get().view.landing, v -> Config.get().view.landing = v, view.landing),
            view("widen", v -> v.widen, (v, x) -> v.widen = x),
            view("lean", v -> v.lean, (v, x) -> v.lean = x),
            view("wing", v -> v.wing, (v, x) -> v.wing = x),
            view("sound", v -> v.sound, (v, x) -> v.sound = x));
        m.group(t(remote() ? "group.server" : "group.rules"), remote() ? serverRows() : ownRows());

        m.scene("hint", d -> new ViewScenes.Hint()).scene("chase", d -> new ViewScenes.Chase())
            .scene("card", d -> new ViewScenes.Card()).scene("widen", d -> new ViewScenes.Widen()).scene("lean", d -> new ViewScenes.Lean())
            .scene("wing", d -> new ViewScenes.Wing()).scene("sound", d -> new ViewScenes.Sound())
            .scene("speed", d -> new RuleScenes.Speed()).scene("wear", d -> new RuleScenes.Wear());

        m.preset(t("preset.default"));
        m.presetPreview(t("preset.default"), "hint", t("preset.default.note"));
        Map<String, Object> quiet = new LinkedHashMap<>();
        quiet.put("hint", false);
        quiet.put("card", false);
        m.presets.add(new ModDef.Preset(t("preset.quiet"), new Keeping(m, quiet)));
        m.presetPreview(t("preset.quiet"), "hint", t("preset.quiet.note"));
        return m;
    }

    /** The mod's icon once it has one; a feather until then. */
    private static String icon() {
        boolean own = Minecraft.getInstance().getResourceManager().getResource(WingingIt.id("icon.png")).isPresent();
        return own ? WingingIt.ID + ":icon.png" : "minecraft:textures/item/feather.png";
    }

    private static Setting[] ownRows() {
        Config.Rules d = new Config.Rules();
        return new Setting[] {
            choice("speed", names("calm", "normal", "fast"), () -> speedIndex(Config.get().rules), i -> setSpeed(Config.get().rules, i), speedIndex(d)),
            bool("wear", () -> Config.get().rules.wear, v -> Config.get().rules.wear = v, d.wear),
        };
    }

    private static Setting[] serverRows() {
        Config.Rules r = serverRules();
        String none = t("option.none");
        return new Setting[] {
            fixed("speed", r == null ? none : names("calm", "normal", "fast")[speedIndex(r)]),
            fixed("wear", r == null ? none : t(r.wear ? "option.on" : "option.off")),
        };
    }

    private static Setting fixed(String key, String value) {
        return Setting.choice(key, t("setting." + key), t("setting." + key + ".server"), new String[] {value}, () -> 0, i -> {}, 0).preview(key);
    }

    /** A preset that changes only what it names: every other option counts as already set. */
    private static final class Keeping extends AbstractMap<String, Object> {
        private final ModDef mod;
        private final Map<String, Object> named;

        Keeping(ModDef mod, Map<String, Object> named) {
            this.mod = mod;
            this.named = named;
        }

        @Override
        public boolean containsKey(Object key) {
            return named.containsKey(key) || mod.find((String) key) != null;
        }

        @Override
        public Object get(Object key) {
            return named.containsKey(key) ? named.get(key) : mod.find((String) key).get.get();
        }

        @Override
        public Set<Entry<String, Object>> entrySet() {
            return named.entrySet();
        }
    }

    /** Cancel puts back the file's own numbers, not the nearest choice. */
    private static Runnable snapshot() {
        Config c = Config.get();
        double widen = c.view.widen, lean = c.view.lean, wing = c.view.wing, sound = c.view.sound;
        boolean chase = c.view.chase, hint = c.view.hint, landing = c.view.landing, wear = c.rules.wear;
        double cruise = c.rules.flight.cruise, sink = c.rules.flight.sink;
        return () -> {
            Config now = Config.get();
            now.view.widen = widen;
            now.view.lean = lean;
            now.view.wing = wing;
            now.view.sound = sound;
            now.view.chase = chase;
            now.view.hint = hint;
            now.view.landing = landing;
            now.rules.wear = wear;
            now.rules.flight.cruise = cruise;
            now.rules.flight.sink = sink;
            Config.save();
        };
    }
}
