package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The server's flight rules, on joining and when they change. */
public record WorldRules(String rules) implements CustomPacketPayload {
    public static final Type<WorldRules> TYPE = new Type<>(WingingIt.id("rules"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorldRules> CODEC =
        StreamCodec.composite(ByteBufCodecs.STRING_UTF8, WorldRules::rules, WorldRules::new);

    @Override
    public Type<WorldRules> type() {
        return TYPE;
    }
}
