package io.github.profetgit.wingingit.mixin.port;

import io.github.profetgit.wingingit.port.Fabric;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
//? if >=26.1 {
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge and Forge: the mod's values on a player are saved with them and come along after a respawn. */
@Mixin(ServerPlayer.class)
public abstract class PlayerDataMixin implements Fabric.Holder {
    @Unique
    private Map<Fabric.AttachmentType<?>, Object> wingingit$attached;

    @Override
    public Map<Fabric.AttachmentType<?>, Object> wingingit$attached() {
        if (wingingit$attached == null) wingingit$attached = new HashMap<>();
        return wingingit$attached;
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void wingingit$again(ServerPlayer old, boolean alive, CallbackInfo ci) {
        ((Fabric.Holder) old).wingingit$attached().forEach((type, value) -> {
            if (alive || type.keep) wingingit$attached().put(type, value);
        });
    }

    //? if >=26.1 {
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void wingingit$save(ValueOutput out, CallbackInfo ci) {
        wingingit$attached().forEach((type, value) -> wingingit$store(out, type, value));
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static <T> void wingingit$store(ValueOutput out, Fabric.AttachmentType<T> type, Object value) {
        out.store(type.id.toString(), type.codec, (T) value);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void wingingit$load(ValueInput in, CallbackInfo ci) {
        for (Fabric.AttachmentType<?> type : Fabric.ATTACHED) in.read(type.id.toString(), type.codec).ifPresent(v -> wingingit$attached().put(type, v));
    }
    //?} else {
    /*@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void wingingit$save(CompoundTag out, CallbackInfo ci) {
        wingingit$attached().forEach((type, value) -> wingingit$store(out, type, value));
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static <T> void wingingit$store(CompoundTag out, Fabric.AttachmentType<T> type, Object value) {
        type.codec.encodeStart(NbtOps.INSTANCE, (T) value).result().ifPresent(tag -> out.put(type.id.toString(), tag));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void wingingit$load(CompoundTag in, CallbackInfo ci) {
        for (Fabric.AttachmentType<?> type : Fabric.ATTACHED) {
            if (in.contains(type.id.toString()))
                type.codec.parse(NbtOps.INSTANCE, in.get(type.id.toString())).result().ifPresent(v -> wingingit$attached().put(type, v));
        }
    }
    *///?}
}
