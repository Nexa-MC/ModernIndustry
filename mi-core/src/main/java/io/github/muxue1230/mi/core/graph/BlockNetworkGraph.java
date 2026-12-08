package io.github.muxue1230.mi.core.graph;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 单方块网络图基础设施（主规格 4.3、5.3）：电缆、管道、传动轴、数据线缆共用。
 * <p>
 * 只在放置 / 破坏时增量更新连通分量，运行期不扫描：
 * <ul>
 *   <li>加入节点：与相邻节点所在分量合并（小分量并入大分量）。</li>
 *   <li>移除节点：对每个相邻节点重新泛洪它所在的旧分量，可能分裂成多个新分量。</li>
 * </ul>
 * 分量变化通过 {@link Listener} 通知求解器重建（电网求解、管网集总节点等）。
 * 边压缩（只保留端点、分支点和设备）由各介质的求解器在分量上自行完成。
 */
public final class BlockNetworkGraph {
    /** 两个相邻位置之间是否连通（例如两段同电压等级的电缆）。 */
    @FunctionalInterface
    public interface Connectivity {
        boolean connects(long from, long to, Direction direction);
    }

    public interface Listener {
        default void onComponentCreated(int componentId) {}

        default void onComponentRemoved(int componentId) {}

        default void onComponentChanged(int componentId) {}
    }

    private final Long2IntOpenHashMap nodeToComponent = new Long2IntOpenHashMap();
    private final Int2ObjectOpenHashMap<LongOpenHashSet> components = new Int2ObjectOpenHashMap<>();
    private final Connectivity connectivity;
    private Listener listener = new Listener() {};
    private int nextId = 1;

    public BlockNetworkGraph(Connectivity connectivity) {
        this.connectivity = connectivity;
        nodeToComponent.defaultReturnValue(0);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean contains(long pos) {
        return nodeToComponent.containsKey(pos);
    }

    /** @return 节点所属分量编号，不存在时为 0 */
    public int componentOf(long pos) {
        return nodeToComponent.get(pos);
    }

    public LongSet nodesOf(int componentId) {
        LongOpenHashSet set = components.get(componentId);
        return set == null ? LongSets.EMPTY_SET : LongSets.unmodifiable(set);
    }

    public int componentCount() {
        return components.size();
    }

    public int nodeCount() {
        return nodeToComponent.size();
    }

    public Int2ObjectMap<LongOpenHashSet> componentsView() {
        return components;
    }

    /** 加入节点，返回它最终所在的分量编号。 */
    public int add(long pos) {
        if (contains(pos)) return componentOf(pos);
        int target = 0;
        LongOpenHashSet targetSet = null;
        // 收集相邻分量，选最大的作为合并目标
        int[] neighbors = new int[6];
        int n = 0;
        for (Direction d : Direction.values()) {
            long other = BlockPos.offset(pos, d);
            int c = nodeToComponent.get(other);
            if (c != 0 && connectivity.connects(pos, other, d)) {
                neighbors[n++] = c;
                LongOpenHashSet set = components.get(c);
                if (targetSet == null || set.size() > targetSet.size()) {
                    target = c;
                    targetSet = set;
                }
            }
        }
        if (target == 0) {
            target = nextId++;
            targetSet = new LongOpenHashSet();
            components.put(target, targetSet);
            targetSet.add(pos);
            nodeToComponent.put(pos, target);
            listener.onComponentCreated(target);
            return target;
        }
        targetSet.add(pos);
        nodeToComponent.put(pos, target);
        for (int i = 0; i < n; i++) {
            int c = neighbors[i];
            if (c == target || !components.containsKey(c)) continue;
            LongOpenHashSet merged = components.remove(c);
            for (long p : merged) nodeToComponent.put(p, target);
            targetSet.addAll(merged);
            listener.onComponentRemoved(c);
        }
        listener.onComponentChanged(target);
        return target;
    }

    /** 移除节点；必要时把原分量分裂。 */
    public void remove(long pos) {
        int old = nodeToComponent.remove(pos);
        if (old == 0) return;
        LongOpenHashSet oldSet = components.remove(old);
        oldSet.remove(pos);
        if (oldSet.isEmpty()) {
            listener.onComponentRemoved(old);
            return;
        }
        // 从每个相邻节点出发，在旧分量内重新泛洪
        LongOpenHashSet unassigned = oldSet;
        boolean first = true;
        for (Direction d : Direction.values()) {
            long start = BlockPos.offset(pos, d);
            if (!unassigned.contains(start)) continue;
            int id = first ? old : nextId++;
            LongOpenHashSet part = flood(start, unassigned);
            components.put(id, part);
            for (long p : part) nodeToComponent.put(p, id);
            if (first) {
                listener.onComponentChanged(id);
                first = false;
            } else {
                listener.onComponentCreated(id);
            }
        }
        // 与被移除节点不相邻、但原本属于该分量的节点（理论上不会出现），保守地自成分量
        while (!unassigned.isEmpty()) {
            long start = unassigned.iterator().nextLong();
            int id = nextId++;
            LongOpenHashSet part = flood(start, unassigned);
            components.put(id, part);
            for (long p : part) nodeToComponent.put(p, id);
            listener.onComponentCreated(id);
        }
    }

    private LongOpenHashSet flood(long start, LongOpenHashSet pool) {
        LongOpenHashSet result = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(start);
        pool.remove(start);
        result.add(start);
        while (!queue.isEmpty()) {
            long p = queue.dequeueLong();
            for (Direction d : Direction.values()) {
                long q = BlockPos.offset(p, d);
                if (pool.contains(q) && connectivity.connects(p, q, d)) {
                    pool.remove(q);
                    result.add(q);
                    queue.enqueue(q);
                }
            }
        }
        return result;
    }

    /** 导出「节点 → 分量」的只读视图（用于保存或调试）。 */
    public Long2IntMap nodesView() {
        return nodeToComponent;
    }
}
