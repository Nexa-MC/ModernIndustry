package io.github.muxue1230.mi.api.energy;

import org.jetbrains.annotations.Nullable;

/**
 * MI 能源端口（多方块框架 6.1）。物品、流体和 FE 走加载器的通用能力；
 * 电压等级、介质这类 Core 特有语义通过本接口暴露，衍生模组（如 MI: Nuclear）直接经此接入电网与蒸汽网络。
 */
public interface EnergyPort {
    EnergyMedium medium();

    /** 电能端口的电压等级；其他介质为 null。 */
    @Nullable
    VoltageTier tier();

    /** 本 tick 最多还能接收的能量 J。 */
    long acceptable();

    /** 本 tick 最多还能输出的能量 J。 */
    long available();

    /** @return 实际接收的 J */
    long insert(long joules, boolean simulate);

    /** @return 实际取出的 J */
    long extract(long joules, boolean simulate);

    /** 电流类型（主规格 4.6）；默认交直流通用。0.5 新增。 */
    @org.jetbrains.annotations.ApiStatus.Experimental
    default CurrentType currentType() {
        return CurrentType.ANY;
    }
}
