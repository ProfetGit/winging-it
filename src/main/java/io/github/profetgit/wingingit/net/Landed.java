package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → player: a long flight ended. Blocks flown, the highest point above the take-off, and whether it beat the player's farthest one before. */
public record Landed(int distance, int high, boolean best) implements CustomPacketPayload {
    public static final Type<Landed> TYPE = new Type<>(WingingIt.id("landed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Landed> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, Landed::distance, ByteBufCodecs.VAR_INT, Landed::high,
            ByteBufCodecs.BOOL, Landed::best, Landed::new);

    @Override
    public Type<Landed> type() {
        return TYPE;
    }
}
