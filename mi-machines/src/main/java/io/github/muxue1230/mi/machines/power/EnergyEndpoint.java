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

    /**
     * 产出端被电网倒拖（逆功率，主规格 4.6）：并网发电机进汽不足时要从电网吸的能量 J。默认 0。
     * 网络把它当成一个取用端，送来的能量经 {@link #acceptMotoring} 交回发电机。
     */
    default long motoringDemand() {
        return 0;
    }

    default long acceptMotoring(long joules) {
        return 0;
    }

    /**
     * 储能端（飞轮、超级电容）：网络每次求解先看其余产出端够不够其余取用端，
     * 够就把它当最后才分的取用端充电（只吃余量），不够就把它当产出端放电。
     * 储能端的 {@link #isProducer} 应为 false，{@link #available} 是能放出的能量，{@link #demand} 是还能充进的能量。
     */
    default boolean isStorage() {
        return false;
    }

    /** 接入了电压更高的网络（没有保护装置）：设备损毁。 */
    default void overvoltage() {}

    // ---- 交直流（主规格 4.6）----

    /** 接错电流类型时设备的反应。 */
    enum WrongCurrent {
        /** 含线圈、变压器、电力电子器件或蓄电池：近似短路过流，有保护跳闸，无保护损毁。 */
        OVERCURRENT,
        /** 电化学设备接交流：不产出，电能变成热（设施逻辑自己处理磨损）。 */
        NO_OUTPUT,
        /** 照常工作（整流器交流侧接直流：二极管直通）。 */
        NONE
    }

    /** 取用端要的电 / 产出端送的电；电网据此定类型。机械能不看。 */
    default io.github.muxue1230.mi.api.energy.CurrentType currentType() {
        return io.github.muxue1230.mi.api.energy.CurrentType.ANY;
    }

    /** 交流产出端：能否单独建网（同步发电机、构网型逆变器、变压器出线）。跟网电源（跟网逆变器、变流器交流侧）为 false。 */
    default boolean gridForming() {
        return true;
    }

    /** 取用端接错电流类型时的反应；默认交直流通用的不受影响，其余按过流处理。 */
    default WrongCurrent wrongCurrent() {
        return currentType() == io.github.muxue1230.mi.api.energy.CurrentType.ANY ? WrongCurrent.NONE : WrongCurrent.OVERCURRENT;
    }

    /** 过流且没有保护：设备烧毁（默认同过压损毁）。 */
    default void burnOut() {
        overvoltage();
    }

    /** 交流构网产出端的相位（同步发电机、构网型逆变器、变电站出线）；其余 null。 */
    default @org.jetbrains.annotations.Nullable PhaseSource phaseSource() {
        return null;
    }

    /** 电网每次求解告诉取用端它是否接错了电流类型（GUI / Jade 显示用）。 */
    default void setCurrentMismatch(boolean mismatch) {}

    // ---- 机械网络的扭矩（主规格 4.3：过载时转速下降，扭矩不足则停转）----

    /** 产出端：额定功率 W（电动机 10 kW）；不限为 Long.MAX_VALUE。 */
    default long ratedPower() {
        return Long.MAX_VALUE;
    }

    /** 产出端：能提供的最大扭矩 N·m（堵转扭矩）；不限为无穷大。 */
    default double maxTorque() {
        return Double.POSITIVE_INFINITY;
    }

    /** 产出端：网络求解后告知它承担的负载扭矩 N·m（齿轮箱据此向上游要扭矩）。 */
    default void onLoad(double torque) {}

    /** 取用端：当前负载扭矩 N·m（设备运行时由设施逻辑设定；空闲为 0）。 */
    default double loadTorque() {
        return 0;
    }

    static double radPerSecond(double rpm) {
        return rpm * Math.PI / 30;
    }
}
