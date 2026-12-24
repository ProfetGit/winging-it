package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How a player's glider hangs in the air, for you and for the others: worked out from the way they move, eased every
 * tick and drawn between ticks. (A simple pose for M1; swing, billow and flare come in M4.)
 */
public final class GlidePose {
    public interface Holder {
        GlidePose wingingit$pose();
    }

    /** What the renderer gets: 0..1 unfolded, degrees of bank (right down) and nose (up), and seconds for the sway. */
    public record Shown(float open, float bank, float nose, float sway) {}

    public static final RenderStateDataKey<Shown> KEY = RenderStateDataKey.create(() -> "wingingit glide");
    private static final float STEP = (float) (GlidePhysics.DT / GlidePhysics.UNFOLD);

    private float open, openO, bank, bankO, nose, noseO;
    private double vx, vy, vz, course = Double.NaN;

    public static GlidePose of(Player p) {
        return ((Holder) p).wingingit$pose();
    }

    void tick(Player p) {
        openO = open;
        bankO = bank;
        noseO = nose;
        Glide g = Glide.of(p);
        open = Mth.clamp(open + (g.open() ? STEP : -STEP), 0, 1);
        if (open <= 0) {
            bank = nose = 0;
            course = Double.NaN;
            return;
        }
        float wantBank = 0, wantNose = 0;
        if (g.flight != null) {
            wantBank = (float) g.flight.bank(ClientSky.of(p.level()).rules().flight);
            wantNose = (float) Math.toDegrees(g.flight.path);
        } else if (g.open()) {
            Vec3 d = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
            vx += (d.x - vx) * 0.35;
            vy += (d.y - vy) * 0.35;
            vz += (d.z - vz) * 0.35;
            double flat = Math.hypot(vx, vz);
            if (flat > 0.1) {
                double now = Math.toDegrees(Math.atan2(-vx, vz));
                if (!Double.isNaN(course)) wantBank = (float) Mth.clamp(GlidePhysics.wrap(now - course) * 20 / 75 * 34, -40, 40);
                course = now;
                wantNose = (float) Math.toDegrees(Math.atan2(vy, flat));
            }
        }
        bank += (wantBank - bank) * 0.3f;
        nose += (Mth.clamp(wantNose, -45, 35) - nose) * 0.3f;
    }

    public boolean shown() {
        return open > 0 || openO > 0;
    }

    public Shown at(float partial, float age) {
        return new Shown(Mth.lerp(partial, openO, open), Mth.lerp(partial, bankO, bank), Mth.lerp(partial, noseO, nose), age / 20f);
    }
}
