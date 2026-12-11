package io.github.muxue1230.mi.multiblock.definition;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.api.multiblock.StructureKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 一种结构的完整描述（不可变）。由 {@link StructureDefinitionParser} 从
 * {@code data/<ns>/mi/structure/<name>.json} 解码，资源 ID 即结构 ID。
 *
 * @param head       固定结构的整个图样；模块化结构的头部（控制器必须在这里）
 * @param segments   模块化结构的可重复段，按定义顺序依次匹配
 * @param tail       模块化结构的尾部
 * @param hash       定义内容哈希：整合包修改结构后，已成型结构会在加载时完整重验
 */
public record StructureDefinition(ResourceLocation id, StructureKind kind, Block controller,
                                  Map<Character, BlockMatcher> keys, PatternPart head,
                                  List<SegmentDefinition> segments, Optional<PatternPart> tail,
                                  Map<PortType, PortConstraint> ports, Map<String, SlotDefinition> slots,
                                  boolean allowMirror, boolean allowRotate,
                                  CompoundTag parameters, CapabilitySet capabilities,
                                  Optional<ResourceLocation> logic, int hash) {

    public boolean isModular() {
        return kind == StructureKind.MODULAR;
    }

    /** 给定每种段的次数，按「head → 段 × n → tail」展开所有格子（相对控制器）。 */
    public List<Cell> layout(int[] segmentCounts) {
        List<Cell> out = new ArrayList<>(head.cells());
        int z = head.depth();
        for (int i = 0; i < segments.size(); i++) {
            SegmentDefinition seg = segments.get(i);
            int n = i < segmentCounts.length ? segmentCounts[i] : 0;
            for (int k = 0; k < n; k++) {
                for (Cell c : seg.part().cells()) out.add(c.shiftZ(z));
                z += seg.part().depth();
            }
        }
        if (tail.isPresent()) {
            for (Cell c : tail.get().cells()) out.add(c.shiftZ(z));
        }
        return out;
    }

    /** 所有段取最大次数时，成员离控制器最远的切比雪夫距离（未成型控制器据此监听周围方块变化）。 */
    public int reach() {
        int[] counts = new int[segments.size()];
        for (int i = 0; i < counts.length; i++) counts[i] = Math.min(32, segments.get(i).max());
        int r = 0;
        for (Cell c : layout(counts)) r = Math.max(r, Math.max(Math.abs(c.x()), Math.max(Math.abs(c.y()), Math.abs(c.z()))));
        return r;
    }

    /** head 起点相对控制器的 Z 偏移为 -originZ；段与 tail 的格子坐标已包含这一偏移。 */
    public int[] defaultSegmentCounts() {
        int[] counts = new int[segments.size()];
        for (int i = 0; i < counts.length; i++) counts[i] = segments.get(i).min();
        return counts;
    }
}
