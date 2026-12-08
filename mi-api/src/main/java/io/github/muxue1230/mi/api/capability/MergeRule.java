package io.github.muxue1230.mi.api.capability;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 多个来源提供同一能力时的合并规则（多方块框架 6.2）。 */
public enum MergeRule implements StringRepresentable {
    /** 取最小值：例如耐压等级由最弱的部件决定。 */
    MIN("min"),
    /** 取最大值：例如最高加热温度。 */
    MAX("max"),
    /** 求和：例如搅拌功率、阳极数量。 */
    SUM("sum"),
    /** 布尔「有任一即可」。 */
    ANY("any");

    public static final StringRepresentable.EnumCodec<MergeRule> CODEC = StringRepresentable.fromEnum(MergeRule::values);
    private final String name;

    MergeRule(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public long merge(long a, long b) {
        return switch (this) {
            case MIN -> Math.min(a, b);
            case MAX -> Math.max(a, b);
            case SUM -> a + b;
            case ANY -> (a != 0 || b != 0) ? 1 : 0;
        };
    }
}
