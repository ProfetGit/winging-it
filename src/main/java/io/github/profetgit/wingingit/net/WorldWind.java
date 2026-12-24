package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → player on joining, and again when the server's settings change: the wind's seed and the flight rules. */
public record WorldWind(long seed, String rules) implements CustomPacketPayload {
    public static final Type<WorldWind> TYPE = new Type<>(WingingIt.id("wind"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorldWind> CODEC =
        StreamCodec.composite(ByteBufCodecs.LONG, WorldWind::seed, ByteBufCodecs.STRING_UTF8, WorldWind::rules, WorldWind::new);

    @Override
    public Type<WorldWind> type() {
        return TYPE;
    }
}
