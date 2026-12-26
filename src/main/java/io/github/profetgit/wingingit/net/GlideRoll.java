package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: my glider rolls, that way ({@code player} is ignored). Server → everyone who sees the player: theirs does. */
public record GlideRoll(int player, boolean right) implements CustomPacketPayload {
    public static final Type<GlideRoll> TYPE = new Type<>(WingingIt.id("roll"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlideRoll> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, GlideRoll::player, ByteBufCodecs.BOOL, GlideRoll::right, GlideRoll::new);

    @Override
    public Type<GlideRoll> type() {
        return TYPE;
    }
}
