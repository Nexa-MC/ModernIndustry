package io.github.muxue1230.mi.machines.world;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * 地下油藏（主规格 8.8 流体矿床）：主世界按 4×4 区块分区，每区约一半概率有一个油藏，落在区内某一个区块。
 * 油藏位置和储量只由世界种子决定，不占存档；存档只记每个油藏已采出多少（{@link SavedData}）。
 * 储量 50 万–500 万 mB；采出 90% 后产量降到 10% 并永久保持（不会彻底枯竭）。
 */
public final class OilReservoirs extends SavedData {
    public static final int REGION = 4;
    public static final long MIN_RESERVE = 500_000;
    public static final long MAX_RESERVE = 5_000_000;
    private static final String NAME = "mi_oil_reservoirs";

    /** 某区块的油藏；没有返回 null。 */
    public record Reservoir(ChunkPos chunk, long reserve, long extracted) {
        public long remaining() {
            return Math.max(0, reserve - extracted);
        }

        /** 当前产量倍率：采出 90% 以后为 0.1；服务端配置为无限储量时恒为 1。 */
        public double rate() {
            if (io.github.muxue1230.mi.core.config.MiServerConfig.infiniteDeposits()) return 1.0;
            return extracted >= reserve * 9 / 10 ? 0.1 : 1.0;
        }
    }

    private final Long2LongOpenHashMap extracted = new Long2LongOpenHashMap();
    /** 指令或测试指定的油藏（区块 → 储量），优先于种子生成的。 */
    private final Long2LongOpenHashMap placed = new Long2LongOpenHashMap();

    private static long hash(long seed, int rx, int rz) {
        long h = seed ^ (rx * 0x9E3779B97F4A7C15L) ^ (rz * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    /** 种子决定的油藏（不含开采进度）。 */
    static @Nullable Reservoir generated(long seed, ChunkPos cp) {
        int rx = Math.floorDiv(cp.x, REGION), rz = Math.floorDiv(cp.z, REGION);
        long h = hash(seed, rx, rz);
        if ((h & 1) == 0) return null;
        int ox = (int) ((h >>> 8) & 0xFF) % REGION, oz = (int) ((h >>> 16) & 0xFF) % REGION;
        if (cp.x != rx * REGION + ox || cp.z != rz * REGION + oz) return null;
        double f = ((h >>> 24) & 0xFFFF) / 65535.0;
        return new Reservoir(cp, Mth.lfloor(MIN_RESERVE + f * (MAX_RESERVE - MIN_RESERVE)), 0);
    }

    public static OilReservoirs get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(OilReservoirs::new, OilReservoirs::load, null), NAME);
    }

    /** 某区块的油藏（只有主世界有）。 */
    public static @Nullable Reservoir at(ServerLevel level, ChunkPos cp) {
        OilReservoirs data = get(level);
        if (data.placed.containsKey(cp.toLong())) {
            long reserve = data.placed.get(cp.toLong());
            return reserve <= 0 ? null : new Reservoir(cp, reserve, data.extracted.get(cp.toLong()));
        }
        if (level.dimension() != Level.OVERWORLD) return null;
        Reservoir r = generated(level.getSeed(), cp);
        if (r == null) return null;
        double mul = io.github.muxue1230.mi.core.config.MiServerConfig.infiniteDeposits() ? 1
                : io.github.muxue1230.mi.core.config.MiServerConfig.depositReserveMultiplier;
        return new Reservoir(cp, Math.max(1, Math.round(r.reserve() * mul)), data.extracted.get(cp.toLong()));
    }

    /** 以 center 为中心、半径 radius 区块内最近的油藏。 */
    public static @Nullable Reservoir nearest(ServerLevel level, ChunkPos center, int radius) {
        Reservoir best = null;
        int bestD = Integer.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                Reservoir r = at(level, new ChunkPos(center.x + dx, center.z + dz));
                int d = dx * dx + dz * dz;
                if (r != null && d < bestD) {
                    best = r;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /**
     * 从油藏采油。
     * @param want 满产时这一步要采的 mB
     * @return 实际采出的 mB（按产量倍率打折）
     */
    public static long extract(ServerLevel level, ChunkPos cp, long want) {
        Reservoir r = at(level, cp);
        if (r == null || want <= 0) return 0;
        long n = Math.max(1, Math.round(want * r.rate()));
        OilReservoirs data = get(level);
        data.extracted.addTo(cp.toLong(), n);
        data.setDirty();
        return n;
    }

    /** 测试用：直接设已采出量。 */
    public static void setExtracted(ServerLevel level, ChunkPos cp, long n) {
        OilReservoirs data = get(level);
        data.extracted.put(cp.toLong(), n);
        data.setDirty();
    }

    /** 在指定区块放一个油藏（指令、测试用）；储量 0 表示这里没有油藏。 */
    public static void place(ServerLevel level, ChunkPos cp, long reserve) {
        OilReservoirs data = get(level);
        data.placed.put(cp.toLong(), reserve);
        data.setDirty();
    }

    /** 测试用：找一个有油藏的区块。 */
    public static ChunkPos find(ServerLevel level, ChunkPos near) {
        for (int r = 0; r < 64; r++) {
            Reservoir res = nearest(level, near, r);
            if (res != null) return res.chunk();
        }
        throw new IllegalStateException("no reservoir nearby");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (var e : extracted.long2LongEntrySet()) {
            CompoundTag t = new CompoundTag();
            t.putLong("chunk", e.getLongKey());
            t.putLong("extracted", e.getLongValue());
            list.add(t);
        }
        tag.put("reservoirs", list);
        ListTag pl = new ListTag();
        for (var e : placed.long2LongEntrySet()) {
            CompoundTag t = new CompoundTag();
            t.putLong("chunk", e.getLongKey());
            t.putLong("reserve", e.getLongValue());
            pl.add(t);
        }
        tag.put("placed", pl);
        return tag;
    }

    private static OilReservoirs load(CompoundTag tag, HolderLookup.Provider registries) {
        OilReservoirs d = new OilReservoirs();
        for (Tag t : tag.getList("reservoirs", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.extracted.put(c.getLong("chunk"), c.getLong("extracted"));
        }
        for (Tag t : tag.getList("placed", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            d.placed.put(c.getLong("chunk"), c.getLong("reserve"));
        }
        return d;
    }
}
