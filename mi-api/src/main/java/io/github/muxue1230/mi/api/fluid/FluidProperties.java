package io.github.muxue1230.mi.api.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.muxue1230.mi.api.unit.Temperature;

/**
 * 流体的热物性（主规格 5.2「流体温度」）。由数据包 {@code data/<ns>/mi/fluid/*.json} 定义，可被整合包覆盖；JSON 中温度写 °C。
 *
 * @param freezingPoint  凝固点（或冷凝点），0.1 K；低于它时金属液「冻结」堵管，蒸汽冷凝成水。0 = 不凝固
 * @param boilingPoint   沸点，0.1 K；0 = 不适用
 * @param specificHeat   比热容 J/(kg·K)
 * @param density        密度 kg/m³（1 mB = 1 L）
 * @param corrosive      腐蚀性：普通钢管会持续损耗并泄漏
 * @param hazardous      有害：泄漏到世界时计入区块污染
 * @param gaseous        气体：与液体共用管道模型，额外有压缩比
 */
public record FluidProperties(int freezingPoint, int boilingPoint, int specificHeat, int density,
                              boolean corrosive, boolean hazardous, boolean gaseous) {
    /** JSON 中温度写摄氏度，内部为 0.1 K；0 表示不适用。 */
    private static final Codec<Integer> CELSIUS = Codec.DOUBLE.xmap(
            c -> c == 0 ? 0 : Temperature.ofCelsius(c),
            k -> k == 0 ? 0 : Temperature.toCelsius(k));

    /** 未定义热物性的流体按常温水处理，不会冻结。 */
    public static final FluidProperties DEFAULT = new FluidProperties(0, 0, 4186, 1000, false, false, false);

    public static final Codec<FluidProperties> CODEC = RecordCodecBuilder.create(i -> i.group(
            CELSIUS.optionalFieldOf("freezing_point", 0).forGetter(FluidProperties::freezingPoint),
            CELSIUS.optionalFieldOf("boiling_point", 0).forGetter(FluidProperties::boilingPoint),
            Codec.INT.optionalFieldOf("specific_heat", 4186).forGetter(FluidProperties::specificHeat),
            Codec.INT.optionalFieldOf("density", 1000).forGetter(FluidProperties::density),
            Codec.BOOL.optionalFieldOf("corrosive", false).forGetter(FluidProperties::corrosive),
            Codec.BOOL.optionalFieldOf("hazardous", false).forGetter(FluidProperties::hazardous),
            Codec.BOOL.optionalFieldOf("gaseous", false).forGetter(FluidProperties::gaseous)
    ).apply(i, FluidProperties::new));

    public boolean isFrozenAt(int temperature) {
        return freezingPoint > 0 && temperature < freezingPoint;
    }

    /** 环境温度下的默认温度。 */
    public int defaultTemperature() {
        return Temperature.AMBIENT;
    }
}
