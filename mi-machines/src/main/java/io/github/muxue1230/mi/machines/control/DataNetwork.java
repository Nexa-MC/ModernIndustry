package io.github.muxue1230.mi.machines.control;

import io.github.muxue1230.mi.api.control.DataLabeled;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 数据网络：从基础控制器出发，沿数据线缆（和微波中继的无线链路）找到所有贴着线缆（或贴着控制器本身）的设备。
 * 不常驻：控制器自己缓存结果，数据线缆、传感器、控制器增删时全局版本号加一，控制器下次扫描时重建；
 * 另外每 5 秒无条件重建一次（设施、阀门这类不通知版本号的设备也能被发现）。
 */
public final class DataNetwork {
    public static final int MAX_CABLES = 4096;
    private static final AtomicLong VERSION = new AtomicLong();

    private DataNetwork() {}

    public static long version() {
        return VERSION.get();
    }

    public static void changed() {
        VERSION.incrementAndGet();
    }

    /** @return 网络里的设备（不含控制器自己），按发现顺序 */
    public static List<DataLabeled> collect(ServerLevel level, BlockPos origin) {
        List<DataLabeled> out = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongOpenHashSet found = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(origin.asLong());
        seen.add(origin.asLong());
        int cables = 0;
        while (!queue.isEmpty()) {
            BlockPos at = BlockPos.of(queue.dequeueLong());
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                long key = n.asLong();
                if (!seen.add(key) || !level.isLoaded(n)) continue;
                net.minecraft.world.level.block.state.BlockState st = level.getBlockState(n);
                if (st.getBlock() instanceof DataCableBlock) {
                    if (++cables > MAX_CABLES) return out;
                    queue.enqueue(key);
                } else if (st.getBlock() instanceof MicrowaveRelayBlock) {
                    // 微波中继当一段线缆，另外经无线链路接到对端
                    if (++cables > MAX_CABLES) return out;
                    queue.enqueue(key);
                    BlockPos peer = MicrowaveRelayBlock.peer(level, n, st);
                    if (peer != null && seen.add(peer.asLong())) queue.enqueue(peer.asLong());
                } else if (level.getBlockEntity(n) instanceof DataLabeled dl && found.add(key)) {
                    out.add(dl);
                }
            }
        }
        return out;
    }
}
