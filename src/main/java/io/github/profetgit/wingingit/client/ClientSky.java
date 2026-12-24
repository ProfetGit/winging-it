package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.wind.Sky;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The air of the world this player is in, blowing the way the server said. */
public final class ClientSky {
    private static long seed;
    private static Config.@Nullable Rules rules;
    private static @Nullable Sky sky;

    private ClientSky() {}

    static void set(long newSeed, Config.Rules newRules) {
        seed = newSeed;
        rules = newRules;
        if (sky != null) sky.set(seed, rules);
    }

    static void clear() {
        rules = null;
        sky = null;
    }

    public static Sky of(Level level) {
        if (sky == null || sky.level != level) sky = new Sky(level, seed, rules != null ? rules : Config.get().rules);
        return sky;
    }

    /** False on a server without the mod: no wind there, and gliders stay shut. */
    public static boolean known() {
        return rules != null;
    }
}
