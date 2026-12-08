package io.github.muxue1230.mi.api.material;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 一种材料（铁、钢、铜、黄铜……）。由 MI Core 或衍生模组通过数据定义注册。 */
public interface Material {
    ResourceLocation id();

    MaterialProperties properties();

    /** 允许的形态 ID 列表；每种物品形态会自动生成一个物品。 */
    List<ResourceLocation> forms();

    /** 物品贴图着色（0xRRGGBB）。 */
    int color();

    /** 这种材料能达到的最高纯度。 */
    PurityGrade maxPurity();

    default boolean hasForm(ResourceLocation form) {
        return forms().contains(form);
    }

    default String translationKey() {
        return "mi.material." + id().getNamespace() + "." + id().getPath();
    }
}
