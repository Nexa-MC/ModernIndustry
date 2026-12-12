package io.github.muxue1230.mi.multiblock.composite;

import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.multiblock.world.StructureInstance;
import io.github.muxue1230.mi.multiblock.world.StructureWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 一条已识别的产线（组合式结构，框架规格 3.3）：从任一成员出发，沿连接口（出口 link_out 面对面贴下一站的入口 link_in）
 * 向上游找到头站，再向下游走到底，得到成员顺序；符合某条产线定义就是一个产线实例。
 *
 * @param definition 符合的产线定义；不符合任何定义时为空
 * @param members    成员，上游在前
 */
public record CompositeInstance(@Nullable LineRegistry.LineDefinition definition, List<StructureInstance> members) {
    static final int MAX_MEMBERS = 32;

    public boolean valid() {
        return definition != null;
    }

    public List<ResourceLocation> structureIds() {
        return members.stream().map(m -> m.definition().id()).toList();
    }

    /** 识别 {@code from} 所在的产线。 */
    public static CompositeInstance solve(StructureWorld world, StructureInstance from) {
        StructureInstance head = from;
        Set<Integer> seen = new HashSet<>();
        seen.add(head.id());
        for (StructureInstance up; (up = neighbor(world, head, PortRole.LINK_IN, PortRole.LINK_OUT)) != null && seen.add(up.id()); ) {
            head = up;
            if (seen.size() > MAX_MEMBERS) break;
        }
        List<StructureInstance> chain = new ArrayList<>();
        Set<Integer> inChain = new HashSet<>();
        for (StructureInstance cur = head; cur != null && inChain.add(cur.id()) && chain.size() < MAX_MEMBERS;
             cur = neighbor(world, cur, PortRole.LINK_OUT, PortRole.LINK_IN)) {
            chain.add(cur);
        }
        List<ResourceLocation> ids = chain.stream().map(m -> m.definition().id()).toList();
        return new CompositeInstance(LineRegistry.INSTANCE.match(ids).orElse(null), List.copyOf(chain));
    }

    /** 沿自己 {@code own} 角色的连接口找对面 {@code other} 角色连接口所属的结构。 */
    private static @Nullable StructureInstance neighbor(StructureWorld world, StructureInstance self, PortRole own, PortRole other) {
        for (PortInfo p : self.ports()) {
            if (p.role() != own) continue;
            for (Direction d : Direction.values()) {
                BlockPos n = p.pos().relative(d);
                StructureInstance o = world.structureAt(n);
                if (o == null || o == self) continue;
                for (PortInfo q : o.ports()) if (q.pos().equals(n) && q.role() == other) return o;
            }
        }
        return null;
    }
}
