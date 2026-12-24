package io.github.profetgit.wingingit.net;

import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Player → server: I opened (or folded) my glider. */
public record GlideRequest(boolean open) implements CustomPacketPayload {
    public static final Type<GlideRequest> TYPE = new Type<>(WingingIt.id("request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlideRequest> CODEC =
        StreamCodec.composite(ByteBufCodecs.BOOL, GlideRequest::open, GlideRequest::new);

    @Override
    public Type<GlideRequest> type() {
        return TYPE;
    }
}
