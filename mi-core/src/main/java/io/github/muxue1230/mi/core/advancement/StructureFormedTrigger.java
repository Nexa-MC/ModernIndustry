package io.github.muxue1230.mi.core.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * 进度触发器 {@code mi:structure_formed}（开发规格 v1 §4.5）：多方块结构成型时，
 * 给附近（{@link #RADIUS} 格内）的玩家触发。条件 {@code structure} 填结构 id（如 {@code mi:blast_furnace}），
 * 省略时任何结构成型都算。
 */
public class StructureFormedTrigger extends SimpleCriterionTrigger<StructureFormedTrigger.TriggerInstance> {
    /** 成型时给多远内的玩家触发。 */
    public static final double RADIUS = 24;

    @Override
    public Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(ServerPlayer player, ResourceLocation structure) {
        trigger(player, t -> t.matches(structure));
    }

    public record TriggerInstance(Optional<ContextAwarePredicate> player, Optional<ResourceLocation> structure)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(TriggerInstance::player),
                ResourceLocation.CODEC.optionalFieldOf("structure").forGetter(TriggerInstance::structure)
        ).apply(i, TriggerInstance::new));

        boolean matches(ResourceLocation id) {
            return structure.isEmpty() || structure.get().equals(id);
        }
    }
}
