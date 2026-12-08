package io.github.muxue1230.mi.multiblock.match;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.definition.BlockMatcher;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.List;

/**
 * 匹配结果。成功时携带变换、段数、成员位置（含每格匹配器，供局部复验）、端口与模块；
 * 失败时携带「最接近成功」的变换下的错误列表（最多 32 条）。
 */
public record MatchResult(boolean success, StructureDefinition definition, Transform transform, int[] segmentCounts,
                          Long2ObjectOpenHashMap<BlockMatcher> members, List<PortInfo> ports,
                          List<ModuleEntry> modules, CapabilitySet capabilities,
                          List<MatchError> errors, int errorCount) {
    public static final int MAX_ERRORS = 32;

    public record ModuleEntry(net.minecraft.core.BlockPos pos, String slot, net.minecraft.resources.ResourceLocation type,
                              CapabilitySet capabilities) {}

    public static MatchResult failure(StructureDefinition def, Transform t, List<MatchError> errors, int count) {
        return new MatchResult(false, def, t, new int[0], new Long2ObjectOpenHashMap<>(), List.of(), List.of(),
                CapabilitySet.EMPTY, List.copyOf(errors), count);
    }
}
