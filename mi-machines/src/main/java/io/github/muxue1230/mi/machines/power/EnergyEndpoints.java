package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** 查找某位置、某介质的能源设备端。 */
public final class EnergyEndpoints {
    private EnergyEndpoints() {}

    /** 一个方块同时有几种介质的端（电动机：电进、轴出）。 */
    public interface Multi {
        @Nullable EnergyEndpoint endpoint(EnergyMedium medium);
    }

    public static @Nullable EnergyEndpoint find(ServerLevel level, BlockPos pos, EnergyMedium medium) {
        var be = level.getBlockEntity(pos);
        if (be instanceof Multi m) return m.endpoint(medium);
        if (be instanceof EnergyEndpoint e && e.medium().equals(medium)) return e;
        return null;
    }

    /**
     * 不经线路、直接贴着的设备之间送能量（电动机贴着机械轴口、创造模式能源贴着能源口）。
     * @return 送出的 J
     */
    public static long feedAdjacent(ServerLevel level, BlockPos pos, EnergyEndpoint source) {
        long sent = 0;
        for (Direction d : Direction.values()) {
            long have = source.available();
            if (have <= 0) break;
            EnergyEndpoint e = find(level, pos.relative(d), source.medium());
            if (e == null || e.isProducer() || e == source) continue;
            if (source.tier() != null && e.tier() != null && source.tier() != e.tier()) continue;
            long n = e.accept(Math.min(have, e.demand()), source.rpm());
            if (n > 0) sent += source.extract(n);
        }
        return sent;
    }
}
