package io.github.muxue1230.mi.api.capability;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalLong;

/** 不可变的能力集。结构的最终能力 = 定义固有能力 ⊕ 各模块能力（按合并规则）。 */
public final class CapabilitySet {
    public static final CapabilitySet EMPTY = new CapabilitySet(Map.of());
    public static final Codec<CapabilitySet> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG)
            .xmap(CapabilitySet::fromIds, CapabilitySet::toIds);

    private final Map<StructureCapability, Long> values;

    private CapabilitySet(Map<StructureCapability, Long> values) {
        this.values = values;
    }

    public static CapabilitySet of(Map<StructureCapability, Long> values) {
        return values.isEmpty() ? EMPTY : new CapabilitySet(Collections.unmodifiableMap(new LinkedHashMap<>(values)));
    }

    private static CapabilitySet fromIds(Map<ResourceLocation, Long> ids) {
        Map<StructureCapability, Long> map = new LinkedHashMap<>();
        ids.forEach((id, v) -> map.put(StructureCapability.byId(id), v));
        return of(map);
    }

    private Map<ResourceLocation, Long> toIds() {
        Map<ResourceLocation, Long> map = new LinkedHashMap<>();
        values.forEach((k, v) -> map.put(k.id(), v));
        return map;
    }

    public OptionalLong get(StructureCapability capability) {
        Long v = values.get(capability);
        return v == null ? OptionalLong.empty() : OptionalLong.of(v);
    }

    public long getOrZero(StructureCapability capability) {
        return values.getOrDefault(capability, 0L);
    }

    public boolean has(StructureCapability capability) {
        Long v = values.get(capability);
        return v != null && v != 0;
    }

    public Map<StructureCapability, Long> asMap() {
        return values;
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public CapabilitySet merge(CapabilitySet other) {
        if (other.isEmpty()) return this;
        if (isEmpty()) return other;
        Map<StructureCapability, Long> map = new LinkedHashMap<>(values);
        other.values.forEach((k, v) -> map.merge(k, v, (a, b) -> k.rule().merge(a, b)));
        return of(map);
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CapabilitySet other && values.equals(other.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return "CapabilitySet" + values;
    }

    public static final class Builder {
        private final Map<StructureCapability, Long> map = new LinkedHashMap<>();

        public Builder add(StructureCapability capability, long value) {
            map.merge(capability, value, (a, b) -> capability.rule().merge(a, b));
            return this;
        }

        public Builder flag(StructureCapability capability) {
            return add(capability, 1);
        }

        public CapabilitySet build() {
            return of(map);
        }
    }
}
