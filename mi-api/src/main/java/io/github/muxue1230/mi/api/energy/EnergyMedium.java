package io.github.muxue1230.mi.api.energy;

import com.mojang.serialization.Codec;
import io.github.muxue1230.mi.api.MiConstants;
import net.minecraft.resources.ResourceLocation;

/**
 * 能源介质（主规格 4.1）。内部统一用焦耳记账，各介质保留自己的状态量。
 * 核能不属于 Core：由 MI: Nuclear 定义新介质，经 Core 热能 / 蒸汽接口接入。
 */
public record EnergyMedium(ResourceLocation id) {
    public static final Codec<EnergyMedium> CODEC = ResourceLocation.CODEC.xmap(EnergyMedium::new, EnergyMedium::id);

    /** 机械能：转速 rpm、扭矩 N·m，P = τω。 */
    public static final EnergyMedium MECHANICAL = of("mechanical");
    /** 蒸汽：温度、压力、流量，P = 流量 × 焓降。 */
    public static final EnergyMedium STEAM = of("steam");
    /** 电能：电压等级、功率、负载率。 */
    public static final EnergyMedium ELECTRIC = of("electric");
    /** 热能：温度、热量、热容，Q = kΔT。 */
    public static final EnergyMedium HEAT = of("heat");
    /** 化学能：燃料热值。 */
    public static final EnergyMedium CHEMICAL = of("chemical");

    public static EnergyMedium of(String path) {
        return new EnergyMedium(MiConstants.id(path));
    }
}
