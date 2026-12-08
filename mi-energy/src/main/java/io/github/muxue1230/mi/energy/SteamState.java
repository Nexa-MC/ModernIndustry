package io.github.muxue1230.mi.energy;

import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;

/**
 * 蒸汽状态（主规格 4.1）：温度、压力；可用焓降按 MVP 设施规格「通用约定」取两档：
 * 低压蒸汽（10 bar，180 °C）1 mB = 2 kJ；高压过热蒸汽（40 bar，400 °C）1 mB = 3 kJ。中间按压力线性插值。
 *
 * @param temperature 0.1 K
 * @param pressure    Pa
 */
public record SteamState(int temperature, long pressure) {
    public static final SteamState LOW_PRESSURE = new SteamState(Temperature.ofCelsius(180), Units.bar(10));
    public static final SteamState HIGH_PRESSURE = new SteamState(Temperature.ofCelsius(400), Units.bar(40));

    /** 每 mB 的可用焓降 J。低于低压蒸汽状态按比例衰减。 */
    public long enthalpyDropPerMb() {
        double lp = Units.bar(10), hp = Units.bar(40);
        if (pressure <= lp) return Math.round(2_000 * Math.max(0, pressure) / lp);
        if (pressure >= hp) return 3_000;
        return Math.round(2_000 + 1_000 * (pressure - lp) / (hp - lp));
    }

    /** 蒸汽带水：温度低于 150 °C 时汽轮机叶片加速磨损（MVP 设施规格 5.2）。 */
    public boolean isWet() {
        return temperature < Temperature.ofCelsius(150);
    }
}
