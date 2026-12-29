package io.github.profetgit.wingingit.flight;

//? if >=1.20.5 {
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
//?}
//? if >=26.3 {
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
//?} else if >=26.1 {
/*import net.minecraft.advancements.predicates.ContextAwarePredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
*///?} else if >=1.20.5 {
/*import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
*///?} else {
/*import com.google.gson.JsonObject;
import io.github.profetgit.wingingit.WingingIt;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
*///?}
import net.minecraft.server.level.ServerPlayer;
//? if >=26.3 {
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
//?}

/** Advancement trigger {@code wingingit:flight}: a flight that has come this far and this high, both optional. */
public final class FlightTrigger extends SimpleCriterionTrigger<FlightTrigger.Instance> {
    //? if >=1.20.5 {
    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }
    //?} else {
    /*@Override
    public Identifier getId() {
        return WingingIt.id("flight");
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        return new Instance(player, GsonHelper.getAsDouble(json, "distance", 0), GsonHelper.getAsDouble(json, "climb", 0));
    }
    *///?}

    public void trigger(ServerPlayer player, double distance, double climb) {
        trigger(player, i -> distance >= i.distance() && climb >= i.climb());
    }

    //? if >=26.3 {
    public record Instance(Optional<Holder<LootItemCondition>> player, double distance, double climb)
        implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
            LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
            Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(Instance::distance),
            Codec.DOUBLE.optionalFieldOf("climb", 0.0).forGetter(Instance::climb)).apply(i, Instance::new));
    }
    //?} else if >=1.20.5 {
    /*public record Instance(Optional<ContextAwarePredicate> player, double distance, double climb)
        implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
            EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
            Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(Instance::distance),
            Codec.DOUBLE.optionalFieldOf("climb", 0.0).forGetter(Instance::climb)).apply(i, Instance::new));
    }
    *///?} else {
    /*public static final class Instance extends AbstractCriterionTriggerInstance {
        private final double distance, climb;

        Instance(ContextAwarePredicate player, double distance, double climb) {
            super(WingingIt.id("flight"), player);
            this.distance = distance;
            this.climb = climb;
        }

        public double distance() {
            return distance;
        }

        public double climb() {
            return climb;
        }
    }
    *///?}
}
