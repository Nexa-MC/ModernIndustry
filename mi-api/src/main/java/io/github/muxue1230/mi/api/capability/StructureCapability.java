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
    /** 数据里出现、代码尚未注册的能力 ID。 */
    private static final java.util.Set<ResourceLocation> IMPLICIT = ConcurrentHashMap.newKeySet();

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

    /**
     * 注册能力键。同一 ID 再次注册时合并规则必须一致，否则立即抛出 {@link IllegalStateException}：
     * 两个模组对同一能力约定不同的合并方式，悄悄采用先到的一方会让结构能力算错。
     * 数据（结构 / 配方 JSON）先于代码引用了同一 ID 时，那个隐式条目按推断的规则建立；代码随后用别的规则注册也会抛出，
     * 这说明能力键没有在模组初始化时注册（应放在静态初始化里，并在加载数据前触发）。
     */
    public static StructureCapability register(ResourceLocation id, MergeRule rule) {
        StructureCapability existing = KNOWN.computeIfAbsent(id, k -> new StructureCapability(k, rule));
        if (existing.rule() != rule) {
            throw new IllegalStateException("能力 " + id + " 重复注册且合并规则冲突：已有 " + existing.rule().getSerializedName()
                    + (IMPLICIT.contains(id) ? "（由数据隐式建立）" : "") + "，新注册 " + rule.getSerializedName());
        }
        IMPLICIT.remove(id);
        return existing;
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

    /**
     * 按 ID 取能力键。未注册的 ID 按路径前缀推断合并规则（catalyst/ → any，operation/ → sum，其余 → max）并记为隐式条目。
     */
    public static StructureCapability byId(ResourceLocation id) {
        StructureCapability known = KNOWN.get(id);
        if (known != null) return known;
        String path = id.getPath();
        MergeRule rule = path.startsWith("catalyst/") ? MergeRule.ANY : path.startsWith("operation/") ? MergeRule.SUM : MergeRule.MAX;
        return KNOWN.computeIfAbsent(id, k -> {
            IMPLICIT.add(k);
            return new StructureCapability(k, rule);
        });
    }

    /** 当前仍是隐式（只在数据里出现过）的能力 ID，供启动后诊断。 */
    public static java.util.Set<ResourceLocation> implicitIds() {
        return java.util.Set.copyOf(IMPLICIT);
    }
}
