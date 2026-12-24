package io.github.profetgit.wingingit.flight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Advancement trigger {@code wingingit:flight}: a flight that has come this far and this high, both optional. */
public final class FlightTrigger extends SimpleCriterionTrigger<FlightTrigger.Instance> {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    public void trigger(ServerPlayer player, double distance, double climb) {
        trigger(player, i -> distance >= i.distance() && climb >= i.climb());
    }

    public record Instance(Optional<Holder<LootItemCondition>> player, double distance, double climb)
        implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
            LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
            Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(Instance::distance),
            Codec.DOUBLE.optionalFieldOf("climb", 0.0).forGetter(Instance::climb)).apply(i, Instance::new));
    }
}
