package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → player, once ever: you have your first glider. */
public record GlideHint() implements CustomPacketPayload {
    public static final Type<GlideHint> TYPE = new Type<>(WingingIt.id("hint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlideHint> CODEC = StreamCodec.unit(new GlideHint());

    @Override
    public Type<GlideHint> type() {
        return TYPE;
    }
}
