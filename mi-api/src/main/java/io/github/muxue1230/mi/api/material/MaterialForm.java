package io.github.muxue1230.mi.api.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * 材料形态：粉、粒、锭、板、棒、线、管、齿轮、熔融态、废料……（主规格 2.1）。
 *
 * @param id          形态 ID，例如 {@code mi:ingot}
 * @param kind        物品或流体
 * @param unitAmount  一个单位的该形态相当于多少 mB 熔融金属（锭 = 144）；用于熔炼与回收换算
 * @param itemSuffix  自动生成物品 ID 时的后缀，例如 steel + "_ingot"
 */
public record MaterialForm(ResourceLocation id, FormKind kind, long unitAmount, String itemSuffix) {
    public static final Codec<MaterialForm> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(MaterialForm::id),
            FormKind.CODEC.fieldOf("kind").forGetter(MaterialForm::kind),
            Codec.LONG.fieldOf("unit_amount").forGetter(MaterialForm::unitAmount),
            Codec.STRING.fieldOf("item_suffix").forGetter(MaterialForm::itemSuffix)
    ).apply(i, MaterialForm::new));

    public String translationKey() {
        return "mi.form." + id.getNamespace() + "." + id.getPath();
    }
}
