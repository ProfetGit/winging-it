package io.github.profetgit.wingingit.old.client;

import java.util.function.Supplier;

/** Stands for Fabric's key to extra render state; only one is ever made, for the glide pose. */
public final class RenderStateDataKey<T> {
    public static <T> RenderStateDataKey<T> create(Supplier<String> name) {
        return new RenderStateDataKey<>();
    }
}
