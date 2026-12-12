package io.github.muxue1230.mi.multiblock.blueprint;

import io.github.muxue1230.mi.api.multiblock.ModuleBlock;
import io.github.muxue1230.mi.api.multiblock.PortBlock;
import io.github.muxue1230.mi.multiblock.StructureRegistry;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.definition.BlockMatcher;
import io.github.muxue1230.mi.multiblock.definition.Cell;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 建造投影与自动建造共用的「施工图」（框架规格 7.2）：按控制器的朝向把结构定义展开成世界坐标的格子，
 * 标出每格是否已经放对、该放什么。
 */
public final class BlueprintPlan {
    /** 一格施工图。{@code suggestion} 为空表示这格不需要放东西（空气、空模块槽）。 */
    public record Planned(BlockPos pos, BlockMatcher matcher, @Nullable BlockState suggestion, boolean ok, int layer) {}

    private BlueprintPlan() {}

    /** 控制器当前对应的结构定义：已成型用成型的那个，否则用这个控制器的第一个定义。 */
    public static Optional<StructureDefinition> definitionFor(ControllerBlockEntity be) {
        if (be.definitionId() != null) {
            Optional<StructureDefinition> d = StructureRegistry.INSTANCE.get(be.definitionId());
            if (d.isPresent()) return d;
        }
        List<StructureDefinition> defs = StructureRegistry.INSTANCE.forController(be.getBlockState().getBlock());
        return defs.isEmpty() ? Optional.empty() : Optional.of(defs.getFirst());
    }

    /** 展开施工图，按层（自下而上）排序。模块化结构用最少段数。 */
    public static List<Planned> plan(Level level, ControllerBlockEntity be, StructureDefinition def) {
        Transform t = new Transform(be.facing(), false);
        int[] segments = be.segmentCounts().length == def.defaultSegmentCounts().length && be.segmentCounts().length > 0
                ? be.segmentCounts() : def.defaultSegmentCounts();
        List<Planned> out = new ArrayList<>();
        BlockPos origin = be.getBlockPos();
        for (Cell c : def.layout(segments)) {
            if (c.matcher() instanceof BlockMatcher.Any) continue;
            BlockPos p = t.apply(origin, c.x(), c.y(), c.z());
            BlockState now = level.getBlockState(p);
            BlockState s = suggest(c.matcher(), t);
            out.add(new Planned(p, c.matcher(), s == null || s.isAir() ? null : s, c.matcher().test(now, t), c.y()));
        }
        out.sort(Comparator.comparingInt(Planned::layer));
        return out;
    }

    /** 一种格子最常用的放法（投影显示的方块、自动建造优先找的方块）。 */
    public static @Nullable BlockState suggest(BlockMatcher m, Transform t) {
        return switch (m) {
            case BlockMatcher.Controller c -> withFacing(c.block().defaultBlockState(), t.facing());
            case BlockMatcher.BlockIs b -> b.block().defaultBlockState();
            case BlockMatcher.StateIs s -> apply(s, s.block(), t);
            case BlockMatcher.TagIs tag -> BuiltInRegistries.BLOCK.getTag(tag.tag())
                    .flatMap(set -> set.stream().map(Holder::value).findFirst()).map(Block::defaultBlockState).orElse(null);
            case BlockMatcher.Air a -> Blocks.AIR.defaultBlockState();
            case BlockMatcher.Port p -> suggest(p.orElse(), t);
            case BlockMatcher.Slot s -> suggest(s.orElse(), t);
            case BlockMatcher.AnyOf any -> any.options().stream().map(o -> suggest(o, t))
                    .filter(x -> x != null && !x.isAir()).findFirst().orElse(null);
            default -> null;
        };
    }

    /** 用某个方块填这一格的方块状态；这个方块放不进这格时返回空。 */
    public static @Nullable BlockState placeable(BlockMatcher m, Block block, Transform t) {
        BlockState s = block.defaultBlockState();
        if (m instanceof BlockMatcher.StateIs st && st.block() == block) s = apply(st, block, t);
        else if (m instanceof BlockMatcher.Controller) s = withFacing(s, t.facing());
        else if (m instanceof BlockMatcher.AnyOf any) {
            for (BlockMatcher o : any.options()) {
                BlockState x = placeable(o, block, t);
                if (x != null) return x;
            }
            return null;
        }
        if (s.isAir()) return null;
        if (m.test(s, t)) return s;
        // 端口和模块在端口格 / 模块槽里也算对
        if (m instanceof BlockMatcher.Port p && block instanceof PortBlock pb && p.types().contains(pb.portType(s))) return s;
        if (m instanceof BlockMatcher.Slot sl && block instanceof ModuleBlock mb && sl.moduleTypes().contains(mb.moduleType(s))) return s;
        return null;
    }

    private static BlockState withFacing(BlockState s, Direction facing) {
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, facing) : s;
    }

    private static BlockState apply(BlockMatcher.StateIs st, Block block, Transform t) {
        BlockState s = block.defaultBlockState();
        for (Map.Entry<String, String> e : st.properties().entrySet()) {
            Property<?> p = block.getStateDefinition().getProperty(e.getKey());
            if (p == null) continue;
            String v = e.getValue();
            if (p.getValueClass() == Direction.class) {
                Direction d = Direction.byName(v);
                if (d != null) v = t.rotateDirection(d).getSerializedName();
            }
            s = set(s, p, v);
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState set(BlockState s, Property<T> p, String value) {
        return p.getValue(value).map(v -> s.setValue(p, v)).orElse(s);
    }
}
