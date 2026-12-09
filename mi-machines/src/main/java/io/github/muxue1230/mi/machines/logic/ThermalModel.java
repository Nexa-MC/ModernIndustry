package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.unit.Temperature;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 设施的集总热模型：一个温度、一个热容，向环境按温差散热，燃料燃烧加热，放热反应维持炉温。
 * 结构 JSON 的 parameters.thermal：
 * <pre>{@code
 * "thermal": {
 *   "heat_capacity": 50000,      // J/K
 *   "loss": 675,                 // W/K，散热系数
 *   "target": 1500,              // °C，燃料加热的目标温度（恒温器）
 *   "max_heating": 2000000,      // W，燃料加热的最大功率
 *   "fuels": { "mi:coke": 5000000, "minecraft:coal": 4000000 },   // 每个燃料物品的热值 J
 *   "fluid_fuels": { "mi:fuel_oil": 40000, "mi:fuel_gas": 4000 }, // 液体 / 气体燃料每 mB 的热值 J，从流体进料口取
 *   "overheat": 1800,            // °C，超过即磨损内衬（可选）
 *   "scale_with_segments": true, // 模块化结构：热容、散热、加热功率随并行批数放大
 *   "electric": true             // 加热用电（从电能口取），例如铝电解槽的预热
 * }
 * }</pre>
 * 温度内部用开尔文（double），对外 0.1 K。
 */
public record ThermalModel(double heatCapacity, double loss, double target, double maxHeating,
                           Map<Item, Long> fuels, Map<Fluid, Long> fluidFuels, double overheat, boolean scaleWithSegments,
                           boolean electric) {
    public static final double AMBIENT_K = Temperature.toKelvin(Temperature.AMBIENT);

    public static ThermalModel parse(CompoundTag t) {
        Map<Item, Long> fuels = new LinkedHashMap<>();
        CompoundTag f = t.getCompound("fuels");
        for (String key : f.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> fuels.put(item, (long) f.getDouble(key)));
        }
        Map<Fluid, Long> fluidFuels = new LinkedHashMap<>();
        CompoundTag ff = t.getCompound("fluid_fuels");
        for (String key : ff.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            BuiltInRegistries.FLUID.getOptional(id).ifPresent(fluid -> fluidFuels.put(fluid, (long) ff.getDouble(key)));
        }
        double overheat = t.contains("overheat") ? Temperature.toKelvin(Temperature.ofCelsius(t.getDouble("overheat"))) : Double.MAX_VALUE;
        return new ThermalModel(
                positive(t.getDouble("heat_capacity"), 10_000),
                Math.max(0, t.getDouble("loss")),
                Temperature.toKelvin(Temperature.ofCelsius(t.contains("target") ? t.getDouble("target") : 20)),
                Math.max(0, t.getDouble("max_heating")),
                Map.copyOf(fuels), Map.copyOf(fluidFuels), overheat, t.getBoolean("scale_with_segments"), t.getBoolean("electric"));
    }

    private static double positive(double v, double def) {
        return v > 0 ? v : def;
    }

    public long fuelValue(Item item) {
        return fuels.getOrDefault(item, 0L);
    }

    /** 无加热时 dt 秒后的温度：按指数规律趋向环境温度（大步长下也稳定）。 */
    public double cool(double kelvin, double seconds, double scale) {
        if (loss <= 0) return kelvin;
        double k = loss * scale / (heatCapacity * scale);
        return AMBIENT_K + (kelvin - AMBIENT_K) * Math.exp(-k * seconds);
    }
}
