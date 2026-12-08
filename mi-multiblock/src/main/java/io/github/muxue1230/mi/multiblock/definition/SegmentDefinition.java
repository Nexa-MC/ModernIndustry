package io.github.muxue1230.mi.multiblock.definition;

/** 模块化结构的可重复段：沿结构深度方向（Z+）重复 min..max 次。 */
public record SegmentDefinition(String name, PatternPart part, int min, int max) {
}
