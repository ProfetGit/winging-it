package io.github.profetgit.wingingit.compat;

import io.github.profetgit.wingingit.WingingIt;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.geom.ModelPart;

/**
 * Entity Model Features (Fresh Animations, Just Expressions and other packs) moves a model once more after the game has
 * posed it, so arms on the bar would drop again. For a model it moves, the pose waits here until it is done.
 */
public final class Emf {
    private static final Map<Object, Runnable> WAITING = new WeakHashMap<>();
    private static boolean on;

    private Emf() {}

    /** After every other mod has started: the last to ask for the hook is the last to move the model. */
    public static void init() {
        if (!FabricLoader.getInstance().isModLoaded("entity_model_features")) return;
        try {
            EmfHook.register();
            on = true;
        } catch (Throwable t) {
            WingingIt.LOG.warn("Entity Model Features is here, but its hook failed: the arms may not reach the glider ({})", t.toString());
        }
    }

    /** Runs the pose now, or once the pack's animation is done. */
    public static void pose(ModelPart root, Runnable pose) {
        if (on && EmfHook.animates(root)) WAITING.put(root, pose);
        else pose.run();
    }

    /** Models are shared between players: nothing may wait for the next one. */
    public static void clear(ModelPart root) {
        if (on) WAITING.remove(root);
    }

    static void finished(Object root) {
        Runnable pose = WAITING.remove(root);
        if (pose != null) pose.run();
    }
}
