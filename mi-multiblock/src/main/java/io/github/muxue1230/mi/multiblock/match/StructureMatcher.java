package io.github.muxue1230.mi.multiblock.match;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.multiblock.ModuleBlock;
import io.github.muxue1230.mi.api.multiblock.PortBlock;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.definition.BlockMatcher;
import io.github.muxue1230.mi.multiblock.definition.Cell;
import io.github.muxue1230.mi.multiblock.definition.PatternPart;
import io.github.muxue1230.mi.multiblock.definition.PortConstraint;
import io.github.muxue1230.mi.multiblock.definition.SegmentDefinition;
import io.github.muxue1230.mi.multiblock.definition.SlotDefinition;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import io.github.muxue1230.mi.multiblock.world.StructureIndex;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 结构匹配（多方块框架第 3 节）。固定 / 模块化结构在主线程同步匹配，单次成本与结构体积成正比；
 * 只读取已加载区块，遇到未加载区块直接返回「无法验证」，不强制加载。
 */
public final class StructureMatcher {
    private StructureMatcher() {}

    /**
     * 成型尝试：只尝试与控制器朝向一致的变换（允许镜像时 2 种，否则 1 种），返回成功结果或最接近成功的错误。
     *
     * @param selfId 本结构的实例编号（重新成型时自己占用的位置不算冲突）；新结构传 0
     */
    public static MatchResult tryForm(Level level, BlockPos controller, Direction facing, StructureDefinition def,
                                      StructureIndex index, int selfId) {
        if (!def.allowRotate() && facing != Direction.NORTH) {
            return MatchResult.failure(def, new Transform(facing, false), List.of(new MatchError(controller,
                    MatchError.Kind.WRONG_BLOCK, "facing=north", "facing=" + facing.getSerializedName())), 1);
        }
        MatchResult best = null;
        for (boolean mirror : def.allowMirror() ? new boolean[]{false, true} : new boolean[]{false}) {
            Transform t = new Transform(facing, mirror);
            MatchResult r = def.isModular() ? matchModular(level, controller, t, def, index, selfId)
                    : verify(level, controller, t, def, new int[0], index, selfId);
            if (r.success()) return r;
            if (best == null || r.errorCount() < best.errorCount()) best = r;
        }
        return best;
    }

    /** 按已知的变换和段数做一次完整验证（延迟一致性校验、定义变更后的重验都用它）。 */
    public static MatchResult verify(Level level, BlockPos controller, Transform t, StructureDefinition def,
                                     int[] segmentCounts, StructureIndex index, int selfId) {
        Checker checker = new Checker(level, controller, t, index, selfId);
        checker.check(def.layout(segmentCounts.length == def.segments().size() ? segmentCounts : def.defaultSegmentCounts()));
        return checker.finish(def, segmentCounts.length == def.segments().size() ? segmentCounts : def.defaultSegmentCounts());
    }

    private static MatchResult matchModular(Level level, BlockPos controller, Transform t, StructureDefinition def,
                                            StructureIndex index, int selfId) {
        Checker head = new Checker(level, controller, t, index, selfId);
        head.check(def.head().cells());
        if (head.errorCount > 0) return head.finish(def, def.defaultSegmentCounts());

        int[] counts = new int[def.segments().size()];
        int z = def.head().depth();
        Checker failedSegment = null;
        for (int i = 0; i < counts.length; i++) {
            SegmentDefinition seg = def.segments().get(i);
            int k = 0;
            while (k < seg.max()) {
                Checker c = new Checker(level, controller, t, index, selfId);
                c.check(shift(seg.part().cells(), z + k * seg.part().depth()));
                if (c.errorCount > 0) {
                    if (k < seg.min()) failedSegment = c;
                    break;
                }
                k++;
            }
            counts[i] = k;
            if (k < seg.min()) {
                return failedSegment != null ? failedSegment.finish(def, counts) : head.finish(def, counts);
            }
            z += k * seg.part().depth();
        }
        if (def.tail().isPresent()) {
            PatternPart tail = def.tail().get();
            int last = counts.length - 1;
            SegmentDefinition lastSeg = def.segments().get(last);
            Checker tailCheck = new Checker(level, controller, t, index, selfId);
            tailCheck.check(shift(tail.cells(), z));
            // tail 失败时回退一段再试（最多回退到 min），处理「最后一段和 tail 长得像」的情况
            while (tailCheck.errorCount > 0 && counts[last] > lastSeg.min()) {
                counts[last]--;
                z -= lastSeg.part().depth();
                Checker retry = new Checker(level, controller, t, index, selfId);
                retry.check(shift(tail.cells(), z));
                if (retry.errorCount == 0 || retry.errorCount < tailCheck.errorCount) tailCheck = retry;
                if (retry.errorCount == 0) break;
            }
            if (tailCheck.errorCount > 0) return tailCheck.finish(def, counts);
        }
        return verify(level, controller, t, def, counts, index, selfId);
    }

    private static List<Cell> shift(List<Cell> cells, int dz) {
        List<Cell> out = new ArrayList<>(cells.size());
        for (Cell c : cells) out.add(c.shiftZ(dz));
        return out;
    }

    /** 逐格检查并汇总端口、模块。 */
    private static final class Checker {
        final Level level;
        final BlockPos controller;
        final Transform t;
        final StructureIndex index;
        final int selfId;
        final Long2ObjectOpenHashMap<BlockMatcher> members = new Long2ObjectOpenHashMap<>();
        final List<MatchError> errors = new ArrayList<>();
        int errorCount;
        boolean unloaded;

        Checker(Level level, BlockPos controller, Transform t, StructureIndex index, int selfId) {
            this.level = level;
            this.controller = controller;
            this.t = t;
            this.index = index;
            this.selfId = selfId;
        }

        void check(List<Cell> cells) {
            for (Cell c : cells) {
                if (unloaded) return;
                BlockPos pos = t.apply(controller, c.x(), c.y(), c.z());
                if (!level.isLoaded(pos)) {
                    unloaded = true;
                    error(new MatchError(pos, MatchError.Kind.UNLOADED, c.matcher().describe(), "?"));
                    return;
                }
                BlockState state = level.getBlockState(pos);
                if (!c.matcher().test(state, t)) {
                    error(new MatchError(pos, MatchError.Kind.WRONG_BLOCK, c.matcher().describe(),
                            BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()));
                    continue;
                }
                if (!c.matcher().indexed()) continue;
                long key = pos.asLong();
                int owner = index == null ? 0 : index.get(key);
                if (owner != 0 && owner != selfId) {
                    error(new MatchError(pos, MatchError.Kind.OCCUPIED, c.matcher().describe(), "#" + owner));
                    continue;
                }
                members.put(key, c.matcher());
            }
        }

        void error(MatchError e) {
            errorCount++;
            if (errors.size() < MatchResult.MAX_ERRORS) errors.add(e);
        }

        MatchResult finish(StructureDefinition def, int[] counts) {
            if (errorCount > 0) return MatchResult.failure(def, t, errors, errorCount);
            Summary s = summarize(level, def, members, t);
            for (MatchError e : s.errors) error(e.pos() == null ? new MatchError(controller, e.kind(), e.expected(), e.actual()) : e);
            if (errorCount > 0) return MatchResult.failure(def, t, errors, errorCount);
            return new MatchResult(true, def, t, counts.clone(), members, s.ports, s.modules, s.capabilities, List.of(), 0);
        }
    }

    public record Summary(List<PortInfo> ports, List<MatchResult.ModuleEntry> modules, CapabilitySet capabilities,
                          List<MatchError> errors) {
        public Summary {
            ports = List.copyOf(ports);
            modules = List.copyOf(modules);
            errors = List.copyOf(errors);
        }
    }

    /**
     * 汇总端口与模块并检查约束。成型时调用一次；之后只有端口格或模块槽格发生变化时才重新调用。
     */
    public static Summary summarize(Level level, StructureDefinition def, Long2ObjectOpenHashMap<BlockMatcher> members, Transform t) {
        List<PortInfo> ports = new ArrayList<>();
        List<MatchResult.ModuleEntry> modules = new ArrayList<>();
        List<MatchError> errors = new ArrayList<>();
        Map<PortType, Integer> portCounts = new HashMap<>();
        Map<PortType, Map<PortRole, Integer>> roleCounts = new HashMap<>();
        Set<String> filledSlots = new HashSet<>();
        CapabilitySet caps = def.capabilities();
        for (var e : members.long2ObjectEntrySet()) {
            BlockMatcher m = e.getValue();
            if (m instanceof BlockMatcher.Port port) {
                BlockPos pos = BlockPos.of(e.getLongKey());
                BlockState state = level.getBlockState(pos);
                if (port.isPort(state)) {
                    PortBlock pb = (PortBlock) state.getBlock();
                    PortType type = pb.portType(state);
                    PortConstraint constraint = def.ports().get(type);
                    PortRole role = pb.fixedRole(state).orElse(constraint != null ? constraint.defaultRole() : PortRole.NONE);
                    ports.add(new PortInfo(pos, type, role));
                    portCounts.merge(type, 1, Integer::sum);
                    roleCounts.computeIfAbsent(type, k -> new HashMap<>()).merge(role, 1, Integer::sum);
                }
            } else if (m instanceof BlockMatcher.Slot slot) {
                BlockPos pos = BlockPos.of(e.getLongKey());
                BlockState state = level.getBlockState(pos);
                if (slot.isModule(state)) {
                    ModuleBlock mb = (ModuleBlock) state.getBlock();
                    CapabilitySet mc = mb.capabilities(state);
                    modules.add(new MatchResult.ModuleEntry(pos, slot.name(), mb.moduleType(state), mc));
                    caps = caps.merge(mc);
                    filledSlots.add(slot.name());
                }
            }
        }
        for (var e : def.ports().entrySet()) {
            int n = portCounts.getOrDefault(e.getKey(), 0);
            PortConstraint c = e.getValue();
            if (n < c.min() || n > c.max()) {
                errors.add(new MatchError(null, MatchError.Kind.PORT_COUNT,
                        e.getKey().shortName() + " ×" + c.min() + (c.max() == Integer.MAX_VALUE ? "+" : "–" + c.max()),
                        String.valueOf(n)));
            }
            for (var r : c.minByRole().entrySet()) {
                int have = roleCounts.getOrDefault(e.getKey(), Map.of()).getOrDefault(r.getKey(), 0);
                if (have < r.getValue()) {
                    errors.add(new MatchError(null, MatchError.Kind.PORT_COUNT,
                            e.getKey().shortName() + " " + r.getKey().getSerializedName() + " ×" + r.getValue() + "+", String.valueOf(have)));
                }
            }
        }
        for (SlotDefinition slot : def.slots().values()) {
            if (slot.required() && !filledSlots.contains(slot.name())) {
                errors.add(new MatchError(null, MatchError.Kind.MISSING_MODULE, slot.name(), "-"));
            }
        }
        return new Summary(List.copyOf(ports), List.copyOf(modules), caps, errors);
    }
}
