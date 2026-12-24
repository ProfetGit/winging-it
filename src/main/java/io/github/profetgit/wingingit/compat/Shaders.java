package io.github.profetgit.wingingit.compat;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

/** Whether Iris draws the world with a shader pack right now. The only place that names Iris. */
public final class Shaders {
    private static Object api;
    private static Method inUse;

    static {
        if (FabricLoader.getInstance().isModLoaded("iris")) {
            try {
                Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = type.getMethod("getInstance").invoke(null);
                inUse = type.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | LinkageError e) {
                inUse = null;
            }
        }
    }

    private Shaders() {}

    public static boolean on() {
        try {
            return inUse != null && (boolean) inUse.invoke(api);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
