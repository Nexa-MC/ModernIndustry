package io.github.muxue1230.mi.logistics.fluid;

import io.github.muxue1230.mi.api.fluid.FluidProperties;

/**
 * 流体温度的纯计算（主规格 5.2）：混合、散热、相变判断。管网按集总节点每 5 tick 求解一次，不逐方块计算。
 */
public final class FluidThermal {
    private FluidThermal() {}

    /** 按量加权的混合温度（0.1 K）。 */
    public static int mixTemperature(long amountA, int tempA, long amountB, int tempB) {
        long total = amountA + amountB;
        if (total <= 0) return tempA;
        return (int) Math.round((amountA * (double) tempA + amountB * (double) tempB) / total);
    }

    /**
     * 节点向环境散热（牛顿冷却，指数逼近环境温度）。
     *
     * @param lossCoefficient 每 tick 的散热系数 W/K（由管道材料、长度、保温层决定；保温管更小）
     * @param heaterPower     电伴热 / 加热模块功率 W（可抵消散热）
     * @return 新温度，0.1 K
     */
    public static int coolTowardsAmbient(int temperature, int ambient, long amountMb, FluidProperties props,
                                         double lossCoefficient, double heaterPower, int ticks) {
        if (amountMb <= 0) return ambient;
        double massKg = amountMb * props.density() / 1_000_000.0; // 1 mB = 1 L
        double heatCapacity = Math.max(1e-6, massKg * props.specificHeat()); // J/K
        double t = temperature / 10.0, env = ambient / 10.0;
        double seconds = ticks / 20.0;
        // dT/dt = (-k(T - Tenv) + P) / C，解析解
        double k = Math.max(0, lossCoefficient);
        double result;
        if (k == 0) {
            result = t + heaterPower * seconds / heatCapacity;
        } else {
            double equilibrium = env + heaterPower / k;
            result = equilibrium + (t - equilibrium) * Math.exp(-k * seconds / heatCapacity);
        }
        return (int) Math.round(result * 10.0);
    }

    public enum Phase {
        /** 正常流动。 */
        FLOWING,
        /** 低于凝固点：金属液冻结堵管，需要加热重熔或拆管清理。 */
        FROZEN,
        /** 蒸汽低于冷凝点：冷凝成水。 */
        CONDENSED
    }

    public static Phase phase(int temperature, FluidProperties props) {
        if (!props.isFrozenAt(temperature)) return Phase.FLOWING;
        return props.gaseous() ? Phase.CONDENSED : Phase.FROZEN;
    }
}
