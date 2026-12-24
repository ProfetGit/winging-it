package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → everyone who sees the player: this player's glider is open or folded. Repeated every second while open.
 * {@code reopenIn}: ticks before a folded one opens again.
 */
public record GlideState(int player, boolean open, int reopenIn) implements CustomPacketPayload {
    public static final Type<GlideState> TYPE = new Type<>(WingingIt.id("state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlideState> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, GlideState::player, ByteBufCodecs.BOOL, GlideState::open,
            ByteBufCodecs.VAR_INT, GlideState::reopenIn, GlideState::new);

    @Override
    public Type<GlideState> type() {
        return TYPE;
    }
}
