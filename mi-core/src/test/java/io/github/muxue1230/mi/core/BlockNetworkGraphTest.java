package io.github.muxue1230.mi.core;

import io.github.muxue1230.mi.core.graph.BlockNetworkGraph;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class BlockNetworkGraphTest {
    static long p(int x) {
        return BlockPos.asLong(x, 64, 0);
    }

    @Test
    void addingMergesAndRemovingSplits() {
        BlockNetworkGraph g = new BlockNetworkGraph((a, b, d) -> true);
        g.add(p(0));
        g.add(p(2));
        assertEquals(2, g.componentCount());
        g.add(p(1)); // 连接两段
        assertEquals(1, g.componentCount());
        assertEquals(g.componentOf(p(0)), g.componentOf(p(2)));
        g.remove(p(1)); // 断开
        assertEquals(2, g.componentCount());
        assertNotEquals(g.componentOf(p(0)), g.componentOf(p(2)));
        g.remove(p(0));
        g.remove(p(2));
        assertEquals(0, g.componentCount());
        assertEquals(0, g.nodeCount());
    }

    @Test
    void connectivityPredicateIsRespected() {
        // 只有 x 同奇偶的节点互连：相邻节点永远不连通
        BlockNetworkGraph g = new BlockNetworkGraph((a, b, d) -> (BlockPos.getX(a) & 1) == (BlockPos.getX(b) & 1));
        for (int x = 0; x < 4; x++) g.add(p(x));
        assertEquals(4, g.componentCount());
    }
}
