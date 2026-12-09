package io.github.muxue1230.mi.core.registry;

import com.mojang.serialization.Codec;
import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * MI 的数据组件（主规格 8.4）。全部注册 Codec 与 StreamCodec。
 * <ul>
 *   <li>{@code mi:purity}：物品纯度，四级离散，所以同级物品仍可堆叠</li>
 *   <li>{@code mi:temperature}：流体温度，单位 0.1 K（主规格 5.2），挂在加载器的流体栈上</li>
 * </ul>
 */
public final class MiDataComponents {
    public static final RegistryRef<DataComponentType<PurityGrade>> PURITY = MiRegistries.DATA_COMPONENTS.register("purity",
            () -> DataComponentType.<PurityGrade>builder()
                    .persistent(PurityGrade.CODEC)
                    .networkSynchronized(PurityGrade.STREAM_CODEC)
                    .build());

    public static final RegistryRef<DataComponentType<Integer>> TEMPERATURE = MiRegistries.DATA_COMPONENTS.register("temperature",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.intRange(0, Integer.MAX_VALUE))
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** 流体压力 Pa（绝对压力）：桶、罐车等物品形态的流体随身携带；S0 冻结格式，传播计算在后续里程碑。 */
    public static final RegistryRef<DataComponentType<Long>> PRESSURE = MiRegistries.DATA_COMPONENTS.register("pressure",
            () -> DataComponentType.<Long>builder()
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG)
                    .build());

    private MiDataComponents() {}

    public static void init() {
    }
}
