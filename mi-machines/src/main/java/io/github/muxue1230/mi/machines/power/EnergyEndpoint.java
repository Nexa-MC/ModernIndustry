package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import org.jetbrains.annotations.Nullable;

/**
 * 线路网络（电缆、传动轴）一端的设备：能源口、电动机、创造模式能源。
 * 网络每个求解周期从产出端取能量，按需分给取用端。
 */
public interface EnergyEndpoint {
    EnergyMedium medium();

    /** 电压等级；机械能为 null。 */
    @Nullable VoltageTier tier();

    /** true = 往网络送能量（发电机、电动机的轴端）；false = 从网络取能量。 */
    boolean isProducer();

    /** 产出端：现在能送出的能量 J。 */
    long available();

    /** 产出端：被网络取走能量。@return 实际取走的 J */
    long extract(long joules);

    /** 产出端：转速（机械能）。 */
    default double rpm() {
        return 0;
    }

    /** 取用端：还需要的能量 J。 */
    long demand();

    /** 取用端：网络送来能量。@return 实际接收的 J */
    long accept(long joules, double rpm);

    /** 接入了电压更高的网络（没有保护装置）：设备损毁。 */
    default void overvoltage() {}
}
