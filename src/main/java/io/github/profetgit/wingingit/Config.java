package io.github.profetgit.wingingit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import io.github.profetgit.wingingit.wind.Lift;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * {@code config/wingingit.json}, re-read while the game runs when the file changes. Unknown keys stay, missing or bad
 * ones get their defaults. {@link Rules} are the server's to decide and go to every client; {@link Lines} are yours.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve(WingingIt.ID + ".json");

    public static final class Rules {
        /** Speeds and sink in blocks per second, turn in degrees per second. */
        public GlidePhysics.Tuning flight = new GlidePhysics.Tuning();
        public Lift.Tuning lift = new Lift.Tuning();
        /** Times the wind's strength, and the share of it that carries a glider along. */
        public double wind = 1, drift = 0.25;
        /** Flying wears the glider out. */
        public boolean wear = true;
    }

    public static final class Lines {
        /**
         * Most lines at once along the land (0 = off; fires and warm air have a few of their own), how far away they show, how
         * solid, and how big one drawn pixel is (1 = a block's pixel).
         */
        public int count = 12;
        public double range = 48, alpha = 0.9, size = 1;
    }

    /** What only this player sees and hears. */
    public static final class View {
        /** The one-time hint on how to open it, and the distance card after a long flight. */
        public boolean hint = true, landing = true;
        /** Gliding in first person moves the camera out behind you, and back in when you land. */
        public boolean chase = false;
        /** How much the view widens with speed (0..1 of the full 16%), and how much of the wing shows in first person (0..1). */
        public double widen = 1, wing = 1;
        /** How much the camera leans into turns, rolls and sinks with the flight, 0..1. */
        public double lean = 1;
        /** Loudness of the air and the cloth, 0..1. */
        public double sound = 1;
    }

    /** Goes up when default numbers change; an older file then takes the new ones: flight and lift from 4, wind lines from 3. */
    private static final int VERSION = 4;
    public int version = VERSION;
    public Rules rules = new Rules();
    public Lines lines = new Lines();
    public View view = new View();

    private static volatile Config current = new Config();
    private static volatile int generation;
    private static long stamp = -1, polled;

    public static Config get() {
        return current;
    }

    /** Goes up each time the file was read. */
    public static int generation() {
        return generation;
    }

    public static synchronized void load() {
        JsonObject raw = new JsonObject();
        try {
            if (Files.exists(FILE)) {
                JsonElement e = JsonParser.parseString(Files.readString(FILE));
                if (e.isJsonObject()) raw = e.getAsJsonObject();
            }
        } catch (IOException | RuntimeException e) {
            // half-written or broken: leave the file alone and keep flying on what we have
            WingingIt.LOG.warn("Winging It: config unreadable, keeping the last values ({})", e.toString());
            stamp = modified();
            return;
        }
        Config c;
        try {
            c = GSON.fromJson(raw, Config.class);
        } catch (RuntimeException e) {
            WingingIt.LOG.warn("Winging It: config has a bad value, keeping the last values ({})", e.toString());
            stamp = modified();
            return;
        }
        if (c.rules == null || c.version < 4) c.rules = new Rules();
        if (c.lines == null || c.version < 3) c.lines = new Lines();
        c.version = VERSION;
        sane(c.rules);
        if (c.view == null) c.view = new View();
        c.view.widen = range(c.view.widen, 0, 1, 1);
        c.view.wing = range(c.view.wing, 0, 1, 1);
        c.view.lean = range(c.view.lean, 0, 1, 1);
        c.view.sound = range(c.view.sound, 0, 1, 1);
        c.lines.count = Math.clamp(c.lines.count, 0, 200);
        c.lines.range = range(c.lines.range, 8, 128, 48);
        c.lines.alpha = range(c.lines.alpha, 0, 1, 0.9);
        c.lines.size = range(c.lines.size, 0.25, 4, 1);
        generation++;
        write(GSON.toJsonTree(c).getAsJsonObject(), raw);
        // tests run a server on other rules without touching its file
        String test = System.getProperty("wingingit.rules");
        if (test != null) c.rules = rules(test);
        current = c;
    }

    /** Writes what the settings screen changed; the next poll leaves it alone. */
    public static synchronized void save() {
        generation++;
        JsonObject raw = new JsonObject();
        try {
            if (Files.exists(FILE) && JsonParser.parseString(Files.readString(FILE)) instanceof JsonObject o) raw = o;
        } catch (IOException | RuntimeException e) {
            // a broken file is replaced by what the screen shows
        }
        write(GSON.toJsonTree(current).getAsJsonObject(), raw);
    }

    /** Values that would break the flight sums are pulled back into range. */
    private static void sane(Rules r) {
        GlidePhysics.Tuning f = r.flight == null ? r.flight = new GlidePhysics.Tuning() : r.flight, d = new GlidePhysics.Tuning();
        f.cruise = range(f.cruise, 4, 40, d.cruise);
        f.sink = range(f.sink, 0.05, 10, d.sink);
        f.slow = range(f.slow, 2, f.cruise - 0.5, Math.min(d.slow, f.cruise - 0.5));
        f.slowSink = range(f.slowSink, f.sink, 12, Math.max(d.slowSink, f.sink));
        f.dive = range(f.dive, f.cruise + 1, 60, Math.max(d.dive, f.cruise + 1));
        f.diveSink = range(f.diveSink, f.sink, 40, Math.max(d.diveSink, f.sink));
        f.turn = range(f.turn, 5, 360, d.turn);
        Lift.Tuning l = r.lift == null ? r.lift = new Lift.Tuning() : r.lift, e = new Lift.Tuning();
        l.ridge = range(l.ridge, 0, 20, e.ridge);
        l.reach = range(l.reach, 1, 256, e.reach);
        l.lee = range(l.lee, 0, 5, e.lee);
        l.fire = range(l.fire, 0, 20, e.fire);
        l.fireHeight = range(l.fireHeight, 1, 128, e.fireHeight);
        l.hayHeight = range(l.hayHeight, 1, 128, e.hayHeight);
        l.warm = range(l.warm, 0, 20, e.warm);
        l.warmHeight = range(l.warmHeight, 16, 256, e.warmHeight);
        l.hot = range(l.hot, 0, 20, e.hot);
        l.hotHeight = range(l.hotHeight, 1, 64, e.hotHeight);
        l.lakeHeight = range(l.lakeHeight, 1, 64, e.lakeHeight);
        r.wind = range(r.wind, 0, 5, 1);
        r.drift = range(r.drift, 0, 1, 0.25);
    }

    private static double range(double v, double lo, double hi, double other) {
        return Double.isFinite(v) ? Math.clamp(v, lo, hi) : other;
    }

    public static String toJson(Rules rules) {
        return new Gson().toJson(rules);
    }

    /** The server's rules as they came over; the defaults if they can't be read. */
    public static Rules rules(String json) {
        try {
            Rules r = new Gson().fromJson(json, Rules.class);
            if (r == null) return new Rules();
            sane(r);
            return r;
        } catch (RuntimeException e) {
            return new Rules();
        }
    }

    private static void write(JsonObject now, JsonObject raw) {
        merge(now, raw);
        try {
            Files.createDirectories(FILE.getParent());
            String text = GSON.toJson(now);
            if (!Files.exists(FILE) || !Files.readString(FILE).equals(text)) Files.writeString(FILE, text);
        } catch (IOException e) {
            WingingIt.LOG.warn("Winging It: could not write the config ({})", e.toString());
        }
        stamp = modified();
    }

    private static void merge(JsonObject into, JsonObject raw) {
        for (String k : raw.keySet()) {
            if (!into.has(k)) into.add(k, raw.get(k));
            else if (into.get(k).isJsonObject() && raw.get(k).isJsonObject()) merge(into.getAsJsonObject(k), raw.getAsJsonObject(k));
        }
    }

    private static long modified() {
        try {
            return Files.exists(FILE) ? Files.getLastModifiedTime(FILE).toMillis() : -1;
        } catch (IOException e) {
            return -1;
        }
    }

    /** Called every tick by the client and by the server; looks at the file once a second. */
    public static synchronized void poll() {
        long now = System.nanoTime();
        if (now - polled < 1_000_000_000L) return;
        polled = now;
        long m = modified();
        if (m != -1 && m != stamp) load();
    }
}
