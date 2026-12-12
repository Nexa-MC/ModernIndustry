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

    /** 二氧化硫：冶炼与焙烧的烟气，进制酸塔。 */
    // ---- 石化 ----
    /** 原油：抽油机从地下油藏采出。 */
    public static final FluidHandle CRUDE_OIL = liquid("crude_oil", 0x1A1712, 25, 870, 3000);
    public static final FluidHandle NAPHTHA = liquid("naphtha", 0xE8D890, 25, 720, 600);
    public static final FluidHandle DIESEL = liquid("diesel", 0xD8B040, 25, 840, 1200);
    public static final FluidHandle FUEL_OIL = liquid("fuel_oil", 0x8A5A20, 25, 920, 2000);
    public static final FluidHandle HEAVY_OIL = liquid("heavy_oil", 0x302418, 25, 980, 6000);
    /** 轻质混合油：塔段不足 5 层时蒸馏塔只能分出这个。 */
    public static final FluidHandle LIGHT_OIL_MIX = liquid("light_oil_mix", 0xB89850, 25, 780, 900);
    public static final FluidHandle REFINERY_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("refinery_gas", 0xC8C8B0, Temperature.ofCelsius(40)));
    public static final FluidHandle ETHYLENE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("ethylene", 0xE0F0E0, Temperature.ofCelsius(40)));
    public static final FluidHandle PROPYLENE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("propylene", 0xF0E0D0, Temperature.ofCelsius(40)));
    public static final FluidHandle FUEL_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("fuel_gas", 0xB0A890, Temperature.ofCelsius(40)));
    /** 氨：反应釜里氢气 + 压缩空气合成（哈伯法），用于仲钨酸铵和氮化镓外延。 */
    public static final FluidHandle AMMONIA = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("ammonia", 0xE8F0F8, Temperature.ofCelsius(40)));
    /** 四氯化钛：钒钛渣氯化产出，聚合催化剂原料。 */
    public static final FluidHandle TITANIUM_TETRACHLORIDE = liquid("titanium_tetrachloride", 0xE8E8D0, 25, 1730, 800);

    public static final FluidHandle SULFUR_DIOXIDE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("sulfur_dioxide", 0xD8D2A0, Temperature.ofCelsius(300)));
    /** 硫酸（腐蚀性）：制酸塔产出，用于电解、锌浸出、冰晶石合成和浮选药剂。 */
    public static final FluidHandle SULFURIC_ACID = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("sulfuric_acid", 0xE8E070, Temperature.ofCelsius(25), 1830, 2500, 0));
    /** 盐水：岩盐溶于水，氯碱电解原料。 */
    public static final FluidHandle BRINE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("brine", 0xB8D8E8, Temperature.ofCelsius(25), 1200, 1100, 0));
    /** 烧碱液（氢氧化钠溶液）：氯碱电解产出，拜耳法溶出铝土矿。 */
    public static final FluidHandle CAUSTIC_SODA = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("caustic_soda", 0xE0E8F0, Temperature.ofCelsius(25), 1500, 1800, 0));
    /** 氯气（有害）：氯碱电解产出，石化氯化。 */
    public static final FluidHandle CHLORINE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("chlorine", 0xC8E060, Temperature.ofCelsius(25)));
    /** 氢气：氯碱电解产出，石化加氢。 */
    public static final FluidHandle HYDROGEN = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("hydrogen", 0xF0F4FF, Temperature.ofCelsius(25)));
    /** 冰晶石熔体：电弧炉熔化冰晶石得到，铝电解槽的电解质补充。 */
    public static final FluidHandle MOLTEN_CRYOLITE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.liquid("molten_cryolite", 0xF0E0C8, Temperature.ofCelsius(1000), 2100, 3000, 12));
    /** 电解烟气（含氟）：铝电解副产，MVP 只能储存。 */
    public static final FluidHandle FLUE_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("flue_gas", 0x8A8070, Temperature.ofCelsius(150)));

    /** 天然气：抽油机伴生，直接还原竖炉的还原剂，也是锅炉燃料。 */
    public static final FluidHandle NATURAL_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("natural_gas", 0xD8E4EC, Temperature.ofCelsius(25)));
    /** 丁二烯：石脑油在反应釜里蒸汽裂解得到，聚合成合成橡胶。 */
    public static final FluidHandle BUTADIENE = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("butadiene", 0xE8E0C0, Temperature.ofCelsius(40)));

    /** 三氯氢硅：工业硅氯化得到，西门子法原料。 */
    public static final FluidHandle TRICHLOROSILANE = liquid("trichlorosilane", 0xD8E0D0, 25, 1340, 400);
    /** 光刻胶：晶圆线做集成电路用。 */
    public static final FluidHandle PHOTORESIST = liquid("photoresist", 0xC87830, 25, 1050, 1500);
    /** 切削液（乳化液）：机加工中心可选，刀具寿命 ×2。 */
    public static final FluidHandle SEAWATER = liquid("seawater", 0x2F6FB0, 15, 1025, 1000);
    public static final FluidHandle CUTTING_FLUID = liquid("cutting_fluid", 0xE6E2C8, 25, 1000, 1200);

    /** 燃气轮机排气：550 °C 高温烟气，送余热锅炉。 */
    public static final FluidHandle HOT_EXHAUST = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("hot_exhaust", 0xB09070, Temperature.ofCelsius(550)));
    /** 钒电解液：五氧化二钒溶在硫酸里，液流电池站的储能介质。 */
    public static final FluidHandle VANADIUM_ELECTROLYTE = liquid("vanadium_electrolyte", 0x4060C0, 25, 1350, 1300);

    /** 净化烟气：洗涤塔脱掉二氧化硫和粉尘后的烟气，从烟囱排放，污染约为原烟气的十分之一。 */
    public static final FluidHandle TREATED_FLUE_GAS = MiPlatform.get().registerFluid(MiConstants.MOD_ID,
            FluidSpec.gas("treated_flue_gas", 0xC8C8C0, Temperature.ofCelsius(60)));

    private MiFluids() {}

    public static void init() {
    }

    private static FluidHandle liquid(String name, int rgb, int celsius, int density, int viscosity) {
        return MiPlatform.get().registerFluid(MiConstants.MOD_ID, FluidSpec.liquid(name, rgb, Temperature.ofCelsius(celsius), density, viscosity, 0));
    }
}
