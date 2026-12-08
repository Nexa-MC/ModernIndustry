package io.github.muxue1230.mi.api.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.muxue1230.mi.api.unit.Temperature;

/**
 * 材料物性（主规格 2.1）。全部为整数定点，单位见 {@link io.github.muxue1230.mi.api.unit.Units}。
 *
 * @param density            密度 kg/m³
 * @param meltingPoint       熔点，0.1 K（JSON 中写 °C）
 * @param boilingPoint       沸点，0.1 K（JSON 中写 °C；0 = 不适用）
 * @param conductivity       电导率，单位 kS/m（铜约 59600）
 * @param hardness           硬度等级 0–10（刀具硬度须高于工件）
 * @param specificHeat       比热容 J/(kg·K)
 */
public record MaterialProperties(int density, int meltingPoint, int boilingPoint, int conductivity,
                                 int hardness, int specificHeat) {
    /** JSON 中温度写摄氏度（便于整合包作者），内部转换为 0.1 K；0 表示不适用。 */
    static final Codec<Integer> CELSIUS = Codec.DOUBLE.xmap(
            c -> c == 0 ? 0 : Temperature.ofCelsius(c),
            k -> k == 0 ? 0 : Temperature.toCelsius(k));

    public static final MaterialProperties DEFAULT = new MaterialProperties(1000, 0, 0, 0, 1, 1000);

    public static final Codec<MaterialProperties> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("density", 1000).forGetter(MaterialProperties::density),
            CELSIUS.optionalFieldOf("melting_point", 0).forGetter(MaterialProperties::meltingPoint),
            CELSIUS.optionalFieldOf("boiling_point", 0).forGetter(MaterialProperties::boilingPoint),
            Codec.INT.optionalFieldOf("conductivity", 0).forGetter(MaterialProperties::conductivity),
            Codec.intRange(0, 10).optionalFieldOf("hardness", 1).forGetter(MaterialProperties::hardness),
            Codec.INT.optionalFieldOf("specific_heat", 1000).forGetter(MaterialProperties::specificHeat)
    ).apply(i, MaterialProperties::new));
}
