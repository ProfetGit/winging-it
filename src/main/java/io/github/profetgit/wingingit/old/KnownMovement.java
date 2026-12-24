package io.github.profetgit.wingingit.old;

import net.minecraft.world.phys.Vec3;

/** 1.20.1 forgets how a player last moved; the connection remembers it for the mod. */
public interface KnownMovement {
    Vec3 wingingit$known();
}
