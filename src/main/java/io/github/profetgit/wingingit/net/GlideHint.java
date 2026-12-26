package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → player, once ever each: you have your first glider, or, {@code roll}, you have flown long enough to try a roll. */
public record GlideHint(boolean roll) implements CustomPacketPayload {
    public static final Type<GlideHint> TYPE = new Type<>(WingingIt.id("hint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlideHint> CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, GlideHint::roll, GlideHint::new);

    @Override
    public Type<GlideHint> type() {
        return TYPE;
    }
}
