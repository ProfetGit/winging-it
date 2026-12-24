package io.github.profetgit.wingingit.old.net;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Fabric's typed play messages, over 1.20.1's plain channels. */
public final class ServerPlayNetworking {
    public record Context(MinecraftServer server, ServerPlayer player) {}

    public interface PlayPayloadHandler<T extends CustomPacketPayload> {
        void receive(T payload, Context context);
    }

    private ServerPlayNetworking() {}

    public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, PlayPayloadHandler<T> handler) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(type.id(), (server, player, listener, buf, sender) -> {
            T payload = PayloadTypeRegistry.<T>codec(type.id()).decode(buf);
            handler.receive(payload, new Context(server, player));
        });
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload.type().id(), write(payload));
    }

    static FriendlyByteBuf write(CustomPacketPayload payload) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        PayloadTypeRegistry.<CustomPacketPayload>codec(payload.type().id()).encode(buf, payload);
        return buf;
    }
}
