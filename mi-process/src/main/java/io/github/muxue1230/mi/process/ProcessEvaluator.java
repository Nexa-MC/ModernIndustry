package io.github.muxue1230.mi.process;

import io.github.muxue1230.mi.api.capability.StructureCapability;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.process.ProcessEnvironment;

import java.util.Map;

/**
 * 工艺参数求值：给定工艺环境，判断配方能否执行、为什么不能、以多大速度执行。
 * 结果的原因码直接用作设备状态原因，作为数据点暴露给 PLC。
 */
public final class ProcessEvaluator {
    /**
     * @param speed 0..1：供能不足（欠压）时按比例减速，而不是停机（主规格 4.2）
     */
    public record Check(boolean ok, ReasonCode reason, double speed) {
        static Check fail(ReasonCode r) {
            return new Check(false, r, 0);
        }
    }

    public static final ReasonCode PRESSURE_LOW = ReasonCode.of("pressure_low");
    public static final ReasonCode CLEANLINESS_LOW = ReasonCode.of("cleanliness_low");
    public static final ReasonCode PURITY_LOW = ReasonCode.of("purity_low");

    private ProcessEvaluator() {}

    public static Check check(ProcessRecipe recipe, ProcessEnvironment env) {
        ProcessRecipe.Conditions c = recipe.conditions();
        if (c.minTemperature().isPresent() && env.temperature() < c.minTemperature().get()) return Check.fail(ReasonCode.TEMPERATURE_LOW);
        if (c.maxTemperature().isPresent() && env.temperature() > c.maxTemperature().get()) return Check.fail(ReasonCode.OVERHEAT);
        if (c.minPressure().isPresent() && env.pressure() < c.minPressure().get()) return Check.fail(PRESSURE_LOW);
        if (c.maxPressure().isPresent() && env.pressure() > c.maxPressure().get()) return Check.fail(ReasonCode.OVERPRESSURE);
        for (Map.Entry<StructureCapability, Long> e : c.requiredCapabilities().entrySet()) {
            long have = env.capabilities().getOrZero(e.getKey());
            if (have < e.getValue()) return Check.fail(ReasonCode.MISSING_MODULE);
        }
        if (env.cleanliness() < c.cleanliness()) return Check.fail(CLEANLINESS_LOW);
        if (c.minInputPurity().isPresent() && !env.inputPurity().atLeast(c.minInputPurity().get())) return Check.fail(PURITY_LOW);
        double speed = 1.0;
        if (recipe.energy().isPresent()) {
            long need = recipe.energy().get().power();
            if (need > 0) {
                long have = env.availablePower();
                if (have <= 0) return Check.fail(ReasonCode.NO_ENERGY);
                speed = Math.min(1.0, have / (double) need);
            }
        }
        return new Check(true, speed < 1.0 ? ReasonCode.UNDERVOLTAGE : ReasonCode.NONE, speed);
    }
}
