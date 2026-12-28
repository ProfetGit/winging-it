package io.github.profetgit.wingingit.wind;

import io.github.profetgit.wingingit.Config;
import java.util.List;
import net.minecraft.world.level.Level;

/** The air of one loaded world, on the client or the server: the rules it flies by and the lift over its campfires. */
public final class Sky {
    public final Level level;
    private Config.Rules rules;

    public Sky(Level level, Config.Rules rules) {
        this.level = level;
        this.rules = rules;
    }

    public void set(Config.Rules rules) {
        this.rules = rules;
    }

    public Config.Rules rules() {
        return rules;
    }

    public double lift(double x, double y, double z, List<Fires.Fire> fires) {
        double best = 0;
        for (Fires.Fire f : fires) {
            double v = Lift.fire(rules.lift, f.hay(), f.x(), f.y(), f.z(), x, y, z);
            if (v > best && Fires.clear(level, f, y)) best = v;
        }
        return best;
    }

    /** The client's world claims to have every chunk; this asks whether it really does. */
    public boolean loaded(int x, int z) {
        return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
    }
}
