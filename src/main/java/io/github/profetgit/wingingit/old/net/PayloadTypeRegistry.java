package io.github.profetgit.wingingit.old.net;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Which codec reads which message; 1.20.1 channels carry plain bytes. */
public final class PayloadTypeRegistry {
    private static final PayloadTypeRegistry ALL = new PayloadTypeRegistry();

    private final Map<ResourceLocation, StreamCodec<FriendlyByteBuf, ?>> codecs = new HashMap<>();

    private PayloadTypeRegistry() {}

    public static PayloadTypeRegistry playC2S() {
        return ALL;
    }

    public static PayloadTypeRegistry playS2C() {
        return ALL;
    }

    public <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> type, StreamCodec<FriendlyByteBuf, T> codec) {
        codecs.put(type.id(), codec);
    }

    @SuppressWarnings("unchecked")
    static <T> StreamCodec<FriendlyByteBuf, T> codec(ResourceLocation id) {
        return (StreamCodec<FriendlyByteBuf, T>) ALL.codecs.get(id);
    }
}
