package io.github.muxue1230.mi.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.muxue1230.mi.api.material.Material;
import io.github.muxue1230.mi.api.material.MaterialProperties;
import io.github.muxue1230.mi.api.material.PurityGrade;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * 数据驱动的材料定义：{@code data/<ns>/mi/material/<name>.json}。
 * <pre>{@code
 * {
 *   "color": "#8A8F96",
 *   "max_purity": "high",
 *   "forms": ["mi:ingot", "mi:plate", "mi:molten"],
 *   "properties": { "density": 7850, "melting_point": 1510, "conductivity": 6990, "hardness": 5 },
 *   "existing_items": { "mi:ingot": "minecraft:iron_ingot" }
 * }
 * }</pre>
 * {@code existing_items} 把某个形态映射到已有物品（例如原版铁锭），该形态不再自动生成物品。
 */
public record MaterialDefinition(ResourceLocation id, int color, PurityGrade maxPurity, List<ResourceLocation> forms,
                                 MaterialProperties properties, Map<ResourceLocation, ResourceLocation> existingItems)
        implements Material {
    public MaterialDefinition {
        forms = List.copyOf(forms);
        existingItems = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(existingItems));
    }

    /** 颜色写 "#RRGGBB" 字符串或整数。 */
    private static final Codec<Integer> COLOR = Codec.withAlternative(
            Codec.STRING.comapFlatMap(MaterialDefinition::parseColor, c -> String.format("#%06X", c)),
            Codec.INT);

    /** 不含 id 的 JSON 主体；id 来自文件路径。 */
    public static Codec<MaterialDefinition> codec(ResourceLocation id) {
        return RecordCodecBuilder.create(i -> i.group(
                COLOR.optionalFieldOf("color", 0xFFFFFF).forGetter(MaterialDefinition::color),
                PurityGrade.CODEC.optionalFieldOf("max_purity", PurityGrade.HIGH).forGetter(MaterialDefinition::maxPurity),
                ResourceLocation.CODEC.listOf().fieldOf("forms").forGetter(MaterialDefinition::forms),
                MaterialProperties.CODEC.optionalFieldOf("properties", MaterialProperties.DEFAULT).forGetter(MaterialDefinition::properties),
                Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).optionalFieldOf("existing_items", Map.of())
                        .forGetter(MaterialDefinition::existingItems)
        ).apply(i, (color, purity, forms, props, existing) ->
                new MaterialDefinition(id, color, purity, List.copyOf(forms), props, Map.copyOf(existing))));
    }

    private static com.mojang.serialization.DataResult<Integer> parseColor(String s) {
        String hex = s.startsWith("#") ? s.substring(1) : s;
        try {
            return com.mojang.serialization.DataResult.success(Integer.parseInt(hex, 16) & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return com.mojang.serialization.DataResult.error(() -> "颜色格式应为 #RRGGBB：" + s);
        }
    }
}
