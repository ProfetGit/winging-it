package io.github.profetgit.wingingit.old.net;

import net.minecraft.client.Minecraft;

/** The client's half of {@link ServerPlayNetworking}. */
public final class ClientPlayNetworking {
    public record Context(Minecraft client) {}

    public interface PlayPayloadHandler<T extends CustomPacketPayload> {
        void receive(T payload, Context context);
    }

    private ClientPlayNetworking() {}

    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, PlayPayloadHandler<T> handler) {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(type.id(), (client, listener, buf, sender) -> {
            T payload = PayloadTypeRegistry.<T>codec(type.id()).decode(buf);
            handler.receive(payload, new Context(client));
        });
    }

    public static void send(CustomPacketPayload payload) {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(payload.type().id(), ServerPlayNetworking.write(payload));
    }
}
