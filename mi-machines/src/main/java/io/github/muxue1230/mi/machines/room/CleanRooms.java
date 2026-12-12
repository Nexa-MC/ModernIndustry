package io.github.muxue1230.mi.machines.room;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 已封闭的洁净室（空间式结构，框架规格 3.4）：房间控制器扫描完成后登记内部格子，
 * 房间里的设施按 {@link #bonus} 得到额外洁净度。
 */
public final class CleanRooms {
    record Room(LongSet cells, java.util.function.IntSupplier bonus) {}

    private static final Map<ResourceKey<Level>, Map<BlockPos, Room>> ROOMS = new ConcurrentHashMap<>();

    private CleanRooms() {}

    static void put(Level level, BlockPos controller, LongSet cells, java.util.function.IntSupplier bonus) {
        ROOMS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).put(controller.immutable(), new Room(cells, bonus));
    }

    static void remove(Level level, BlockPos controller) {
        Map<BlockPos, Room> m = ROOMS.get(level.dimension());
        if (m != null) m.remove(controller);
    }

    /** 这个位置所在洁净室给的洁净度加成（不在洁净室里为 0）。 */
    public static int bonus(Level level, BlockPos pos) {
        Map<BlockPos, Room> m = ROOMS.get(level.dimension());
        if (m == null) return 0;
        long key = pos.asLong();
        int best = 0;
        for (Room r : m.values()) {
            if (r.cells().contains(key)) best = Math.max(best, r.bonus().getAsInt());
        }
        return best;
    }
}
