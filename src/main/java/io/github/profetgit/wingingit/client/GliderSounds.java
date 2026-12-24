package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** The cloth and the air. All of it is vanilla's own recordings (assets/wingingit/sounds.json); others hear 16 blocks far. */
public final class GliderSounds {
    private static final SoundEvent UNFOLD = near("glider.unfold"), SNAP = near("glider.snap"), FOLD = near("glider.fold"), BOUNCE = near("glider.bounce"),
        FLAP = near("glider.flap"), WIND = near("glider.wind"), RISE = near("glider.rise");
    private static int quiet;
    private static double gustO;
    private static Air wind, rise;

    private GliderSounds() {}

    private static SoundEvent near(String name) {
        return SoundEvent.createFixedRangeEvent(WingingIt.id(name), 16);
    }

    private static void play(Player p, SoundEvent s, float volume, float pitch) {
        float v = volume * (float) Config.get().view.sound;
        if (v > 0.01f) p.level().playLocalSound(p.getX(), p.getY() + 1.8, p.getZ(), s, SoundSource.PLAYERS, v, pitch + (p.getRandom().nextFloat() - 0.5f) * 0.08f, false);
    }

    static void unfold(Player p) {
        play(p, UNFOLD, 0.9f, 1.1f);
        if (p == Minecraft.getInstance().player) {
            wind = air(wind, (LocalPlayer) p, WIND, false);
            rise = air(rise, (LocalPlayer) p, RISE, true);
        }
    }

    static void snap(Player p) {
        play(p, SNAP, 1, 1);
    }

    static void fold(Player p) {
        play(p, FOLD, 0.9f, 0.85f);
    }

    static void bounce(Player p) {
        play(p, BOUNCE, 1, 0.8f);
    }

    /** The worn cloth won't open: a limp flap. */
    public static void limp(Player p) {
        play(p, FLAP, 0.8f, 0.7f);
    }

    /** Your own cloth: a snap when a gust comes in, flutters while it stalls. */
    static void cloth(Player p, float ripple, double gust) {
        if (quiet > 0) quiet--;
        if (gust > 0.35 && gustO <= 0.35) {
            play(p, FLAP, 0.9f, 1);
            quiet = 8;
        } else if (quiet == 0 && ripple > 0.45f) {
            play(p, FLAP, 0.25f + 0.35f * ripple, 1.25f);
            quiet = 7 + p.getRandom().nextInt(9);
        }
        gustO = gust;
    }

    private static Air air(Air old, LocalPlayer p, SoundEvent s, boolean lifting) {
        if (old != null && !old.isStopped() && old.player == p) return old;
        Air a = new Air(p, s, lifting);
        Minecraft.getInstance().getSoundManager().play(a);
        return a;
    }

    /** The air rushing by: louder with speed. The second one only sings while the air carries you up, higher the faster you rise. */
    private static final class Air extends AbstractTickableSoundInstance {
        private final LocalPlayer player;
        private final boolean lifting;
        private float loud, tone = 1;

        Air(LocalPlayer player, SoundEvent s, boolean lifting) {
            super(s, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.lifting = lifting;
            looping = true;
            delay = 0;
            volume = 0.001f;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            Glide g = Glide.of(player);
            GlidePhysics f = g.flight;
            boolean on = g.open() && f != null && !player.isRemoved();
            float want = 0, note = tone;
            if (on) {
                float climb = (float) f.vy;
                if (lifting) {
                    want = 0.32f * Mth.clamp((float) f.lift / 3, 0, 1) * Mth.clamp((climb + 0.6f) / 1.6f, 0, 1);
                    note = 1.25f + 0.13f * Mth.clamp(climb, -1, 5);
                } else {
                    float k = Mth.clamp((float) f.speed / 26, 0, 1.1f);
                    want = 0.10f + 0.75f * k * k;
                    note = 0.82f + 0.35f * k + 0.03f * Mth.clamp(climb, -4, 4);
                }
            }
            loud += (want - loud) * 0.18f;
            tone += (note - tone) * 0.15f;
            volume = Math.max(0.0001f, loud * (float) Config.get().view.sound);
            pitch = tone;
            if (!on && loud < 0.01f) stop();
        }
    }
}
