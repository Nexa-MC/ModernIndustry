package io.github.muxue1230.mi.material.alloy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * 合金定义（主规格 2.5）：由「成分区间」定义，熔炉按实际投料比例判断属于哪种合金。
 * 例如黄铜：铜 60–70%、锌 30–40%。文件：{@code data/<ns>/mi/alloy/<name>.json}。
 *
 * @param result     合金材料 ID
 * @param components 各成分的质量分数区间（0–1）
 */
public record AlloyDefinition(ResourceLocation result, List<Component> components) {
    public AlloyDefinition {
        components = List.copyOf(components);
    }

    public record Component(ResourceLocation material, double min, double max) {
        public static final Codec<Component> CODEC = RecordCodecBuilder.<Component>create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("material").forGetter(Component::material),
                Codec.doubleRange(0, 1).fieldOf("min").forGetter(Component::min),
                Codec.doubleRange(0, 1).fieldOf("max").forGetter(Component::max)
        ).apply(i, Component::new)).validate(c -> c.min <= c.max
                ? DataResult.success(c)
                : DataResult.error(() -> "成分 " + c.material + " 的 min 大于 max"));

        public boolean contains(double fraction) {
            // 允许 1e-9 的浮点误差
            return fraction >= min - 1e-9 && fraction <= max + 1e-9;
        }
    }

    public static final Codec<AlloyDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("result").forGetter(AlloyDefinition::result),
            Component.CODEC.listOf(1, 16).fieldOf("components").forGetter(AlloyDefinition::components)
    ).apply(i, AlloyDefinition::new));
}
