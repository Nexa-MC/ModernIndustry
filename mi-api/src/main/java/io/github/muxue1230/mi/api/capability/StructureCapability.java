package io.github.muxue1230.mi.api.capability;

import io.github.muxue1230.mi.api.MiConstants;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 结构能力键：数值型（long，单位由能力自己约定），按 {@link MergeRule} 合并。
 * 「加热 1200 °C」「搅拌」「催化：镍」之类都是能力；工艺引擎只查询能力集，不关心是哪个模块提供的。
 * <p>
 * 字符串型能力（如催化剂材料 ID）以「每种取值一个布尔能力」表达，例如 {@code mi:catalyst/nickel}。
 */
public record StructureCapability(ResourceLocation id, MergeRule rule) {
    private static final Map<ResourceLocation, StructureCapability> KNOWN = new ConcurrentHashMap<>();

    /** 加热模块可达到的最高温度，0.1 K。 */
    public static final StructureCapability HEAT_MAX_TEMP = register(MiConstants.id("heat_max_temp"), MergeRule.MAX);
    /** 搅拌功率 W；0 = 无搅拌。 */
    public static final StructureCapability STIRRING = register(MiConstants.id("stirring"), MergeRule.SUM);
    /** 冷却能力 W。 */
    public static final StructureCapability COOLING = register(MiConstants.id("cooling"), MergeRule.SUM);
    /** 耐压等级，Pa。 */
    public static final StructureCapability PRESSURE_RATING = register(MiConstants.id("pressure_rating"), MergeRule.MIN);
    /** 耐温等级（内衬上限），0.1 K。 */
    public static final StructureCapability TEMPERATURE_RATING = register(MiConstants.id("temperature_rating"), MergeRule.MIN);

    public static StructureCapability register(ResourceLocation id, MergeRule rule) {
        return KNOWN.computeIfAbsent(id, k -> new StructureCapability(k, rule));
    }

    /** 催化剂能力：每种催化剂材料一个布尔能力。 */
    public static StructureCapability catalyst(ResourceLocation catalystMaterial) {
        return register(ResourceLocation.fromNamespaceAndPath(catalystMaterial.getNamespace(),
                "catalyst/" + catalystMaterial.getPath()), MergeRule.ANY);
    }

    /** 机床工序能力（车/铣/钻/磨），数量 = 工位数。 */
    public static StructureCapability operation(ResourceLocation operation) {
        return register(ResourceLocation.fromNamespaceAndPath(operation.getNamespace(),
                "operation/" + operation.getPath()), MergeRule.SUM);
    }

    public static StructureCapability byId(ResourceLocation id) {
        StructureCapability known = KNOWN.get(id);
        return known != null ? known : register(id, MergeRule.MAX);
    }
}
