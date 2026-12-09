package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.platform.FluidHandle;
import io.github.muxue1230.mi.platform.FluidSpec;
import io.github.muxue1230.mi.platform.MiPlatform;

/** 设施用到的非材料流体（材料的熔融态由 mi-material 自动生成）。 */
public final class MiFluids {
    /** 高炉煤气：1000 mB = 1 MJ（设施规格通用约定），热风炉和锅炉的燃料。 */
    public static final FluidHandle BLAST_FURNACE_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("blast_furnace_gas", 0x6B6F78, Temperature.ofCelsius(200)));
    /** 热风：热风炉产出，送入高炉风口。 */
    public static final FluidHandle HOT_AIR = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("hot_air", 0xE8B070, Temperature.ofCelsius(1000)));
    /** 焦炉煤气：1000 mB = 2 MJ。 */
    public static final FluidHandle COKE_OVEN_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("coke_oven_gas", 0x9FA6B0, Temperature.ofCelsius(80)));
    /** 煤焦油：焦炉副产，焙烧电极的粘结剂，以后进化工。 */
    public static final FluidHandle COAL_TAR = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("coal_tar", 0x1E1A16, Temperature.ofCelsius(80), 1200, 4000, 0));
    /** 松油：原木在焦炉里干馏的副产，T1 低效浮选药剂。 */
    public static final FluidHandle PINE_OIL = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("pine_oil", 0xC89B3C, Temperature.ofCelsius(25), 900, 1500, 0));
    /** 浮选药剂（捕收剂 + 起泡剂）：石化装置产出，石化之前只能从创造模式拿。 */
    public static final FluidHandle FLOTATION_REAGENT = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("flotation_reagent", 0x7FB8A4, Temperature.ofCelsius(25), 1000, 1200, 0));
    /** 低压蒸汽（10 bar，180 °C）：1 mB = 2 kJ 可用焓降。小型锅炉产出。 */
    public static final FluidHandle LOW_PRESSURE_STEAM = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("low_pressure_steam", 0xE6E6E6, Temperature.ofCelsius(180)));
    /** 高压过热蒸汽（40 bar，400 °C）：1 mB = 3 kJ。大型锅炉产出。 */
    public static final FluidHandle HIGH_PRESSURE_STEAM = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("high_pressure_steam", 0xF4F4F8, Temperature.ofCelsius(400)));
    /** 压缩空气：鼓风机产出，转炉鼓风。 */
    public static final FluidHandle COMPRESSED_AIR = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("compressed_air", 0xCFE3F0, Temperature.ofCelsius(25)));

    private MiFluids() {}

    public static void init() {
    }
}
