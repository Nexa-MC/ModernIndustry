package io.github.muxue1230.mi.material.alloy;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 按实际投料判定合金（主规格 2.5）。投料比例落在某个合金的全部成分区间内即产出该合金；
 * 否则为「不合格合金」，只能回收。投料中出现合金定义之外的成分也视为不合格。
 */
public final class AlloyResolver {
    public sealed interface Result {
        /** 合格合金。 */
        record Alloy(AlloyDefinition definition) implements Result {}

        /** 只有一种成分：不是合金，是纯金属重熔。 */
        record Pure(ResourceLocation material) implements Result {}

        /** 比例偏离所有合金区间：不合格合金。 */
        record OffSpec() implements Result {}

        /** 没有投料。 */
        record Empty() implements Result {}
    }

    private AlloyResolver() {}

    /**
     * @param charge 各材料的投料量（同一单位，通常 mB）
     */
    public static Result resolve(Map<ResourceLocation, Long> charge, Collection<AlloyDefinition> alloys) {
        long total = 0;
        for (long v : charge.values()) {
            if (v < 0) throw new IllegalArgumentException("投料量不能为负");
            total += v;
        }
        if (total == 0) return new Result.Empty();
        Set<ResourceLocation> present = new HashSet<>();
        charge.forEach((k, v) -> {
            if (v > 0) present.add(k);
        });
        if (present.size() == 1) return new Result.Pure(present.iterator().next());

        for (AlloyDefinition alloy : alloys) {
            if (matches(alloy, charge, present, total)) return new Result.Alloy(alloy);
        }
        return new Result.OffSpec();
    }

    private static boolean matches(AlloyDefinition alloy, Map<ResourceLocation, Long> charge,
                                   Set<ResourceLocation> present, long total) {
        Set<ResourceLocation> covered = new HashSet<>();
        for (AlloyDefinition.Component c : alloy.components()) {
            double fraction = charge.getOrDefault(c.material(), 0L) / (double) total;
            if (!c.contains(fraction)) return false;
            covered.add(c.material());
        }
        return covered.containsAll(present);
    }

    public static Optional<AlloyDefinition> asAlloy(Result r) {
        return r instanceof Result.Alloy a ? Optional.of(a.definition()) : Optional.empty();
    }
}
