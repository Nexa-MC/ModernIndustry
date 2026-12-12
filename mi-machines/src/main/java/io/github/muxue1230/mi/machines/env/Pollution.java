package io.github.muxue1230.mi.machines.env;

import io.github.muxue1230.mi.core.config.MiServerConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 区块污染（主规格 8.9）：每维度一份存档数据，按区块存大气、水体、土壤三个整数。
 * <p>规格建议用区块数据附件；mi-machines 不依赖加载器，所以存成维度级的 SavedData（按区块键索引），效果相同：
 * 只有非零的区块有记录，区块卸载时暂停、重新加载时按离线轮数结算衰减。</p>
 * <p>每 20 s 一轮，所有维度共用每 tick 5 ms 的预算，超时的区块顺延到下一 tick 接着算。</p>
 */
public final class Pollution extends SavedData {
    public static final String FILE_ID = "mi_pollution";
    /** 所有维度共用的每 tick 预算。 */
    public static final long BUDGET_NANOS = 5_000_000L;
    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static long budgetTick = Long.MIN_VALUE;
    private static long budgetUsed;

    static final class Cell {
        final int[] v = new int[PollutionMath.MEDIA];
        long last;

        boolean empty() {
            return v[0] == 0 && v[1] == 0 && v[2] == 0;
        }
    }

    private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
    private final LongArrayList queue = new LongArrayList();
    private int queueIndex;

    public static Pollution get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Pollution::new, Pollution::load, null), FILE_ID);
    }

    public static long chunkKey(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    // ---- 读 ----

    public int read(long chunk, int medium) {
        Cell c = cells.get(chunk);
        return c == null ? 0 : c.v[medium];
    }

    public int read(BlockPos pos, int medium) {
        return read(chunkKey(pos), medium);
    }

    public int level(BlockPos pos, int medium) {
        return PollutionMath.level(read(pos, medium));
    }

    /** 三项里最重的等级。 */
    public int worstLevel(BlockPos pos) {
        Cell c = cells.get(chunkKey(pos));
        if (c == null) return 0;
        return Math.max(PollutionMath.level(c.v[0]), Math.max(PollutionMath.level(c.v[1]), PollutionMath.level(c.v[2])));
    }

    public int pollutedChunks() {
        return cells.size();
    }

    // ---- 写 ----

    /** 排放：乘服务端配置的排放倍率；污染关闭时什么也不做。 */
    public void emit(ServerLevel level, BlockPos pos, int medium, long points) {
        if (!MiServerConfig.pollutionEnabled || points <= 0) return;
        long scaled = Math.round(points * Math.max(0, MiServerConfig.pollutionEmissionMultiplier));
        if (scaled <= 0) return;
        Cell c = cell(chunkKey(pos), level.getGameTime());
        c.v[medium] = PollutionMath.add(c.v[medium], scaled);
        setDirty();
    }

    /** 治理（植树、土壤改良）：直接扣点，不受排放倍率影响。 */
    public void reduce(BlockPos pos, int medium, long points) {
        long key = chunkKey(pos);
        Cell c = cells.get(key);
        if (c == null || points <= 0) return;
        c.v[medium] = PollutionMath.add(c.v[medium], -points);
        if (c.empty()) cells.remove(key);
        setDirty();
    }

    /** 测试与命令用：直接设定。 */
    public void set(ServerLevel level, BlockPos pos, int medium, int value) {
        long key = chunkKey(pos);
        Cell c = cell(key, level.getGameTime());
        c.v[medium] = Math.max(0, Math.min(PollutionMath.MAX, value));
        if (c.empty()) cells.remove(key);
        setDirty();
    }

    private Cell cell(long key, long now) {
        Cell c = cells.get(key);
        if (c == null) {
            c = new Cell();
            c.last = now;
            cells.put(key, c);
        }
        return c;
    }

    // ---- 每 tick ----

    public void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (queueIndex >= queue.size() && now % PollutionMath.ROUND_TICKS == 0 && !cells.isEmpty()) {
            queue.clear();
            queue.addAll(cells.keySet());
            queueIndex = 0;
        }
        if (queueIndex >= queue.size()) return;
        long tick = level.getServer().getTickCount();
        if (budgetTick != tick) {
            budgetTick = tick;
            budgetUsed = 0;
        }
        long start = System.nanoTime();
        int wind = windDirection(level);
        while (queueIndex < queue.size()) {
            if (budgetUsed + (System.nanoTime() - start) >= BUDGET_NANOS) break;
            process(level, queue.getLong(queueIndex++), now, wind);
        }
        budgetUsed += System.nanoTime() - start;
        if (queueIndex >= queue.size()) queue.clear();
    }

    /** 当天的风向（0 北、1 东、2 南、3 西）：按世界种子和游戏日决定，一天一变。 */
    public static int windDirection(ServerLevel level) {
        long day = level.getDayTime() / 24_000L;
        long h = level.getSeed() * 0x9E3779B97F4A7C15L + day * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        return (int) Math.floorMod(h, 4L);
    }

    private void process(ServerLevel level, long key, long now, int wind) {
        Cell c = cells.get(key);
        if (c == null) return;
        int cx = ChunkPos.getX(key), cz = ChunkPos.getZ(key);
        if (!level.hasChunk(cx, cz)) return; // 卸载期间暂停
        long rounds = (now - c.last) / PollutionMath.ROUND_TICKS;
        if (rounds > 0) {
            for (int m = 0; m < PollutionMath.MEDIA; m++) c.v[m] = PollutionMath.decay(c.v[m], m, rounds);
            c.last += rounds * PollutionMath.ROUND_TICKS;
        }
        double mult = MiServerConfig.pollutionDiffusionMultiplier;
        for (int d = 0; d < 4; d++) {
            int nx = cx + DIRS[d][0], nz = cz + DIRS[d][1];
            if (!level.hasChunk(nx, nz)) continue;
            long nk = ChunkPos.asLong(nx, nz);
            Cell n = cells.get(nk);
            for (int m = 0; m < PollutionMath.MEDIA; m++) {
                int flow = PollutionMath.spread(c.v[m], n == null ? 0 : n.v[m], m, mult, d == wind);
                if (flow <= 0) continue;
                if (m == PollutionMath.WATER && !waterConnected(level, cx, cz, d)) continue;
                if (n == null) {
                    n = cell(nk, now);
                }
                c.v[m] -= flow;
                n.v[m] = PollutionMath.add(n.v[m], flow);
            }
        }
        if (c.empty()) cells.remove(key);
        setDirty();
    }

    /** 两个区块交界处的地表是否都是水（取交界线上 3 个点，任一处相连即算同一水系）。 */
    static boolean waterConnected(ServerLevel level, int cx, int cz, int dir) {
        for (int off : new int[] {3, 8, 13}) {
            int ax, az, bx, bz;
            switch (dir) {
                case 0 -> { ax = (cx << 4) + off; az = cz << 4; bx = ax; bz = az - 1; }
                case 1 -> { ax = (cx << 4) + 15; az = (cz << 4) + off; bx = ax + 1; bz = az; }
                case 2 -> { ax = (cx << 4) + off; az = (cz << 4) + 15; bx = ax; bz = az + 1; }
                default -> { ax = cx << 4; az = (cz << 4) + off; bx = ax - 1; bz = az; }
            }
            if (surfaceWater(level, ax, az) && surfaceWater(level, bx, bz)) return true;
        }
        return false;
    }

    static boolean surfaceWater(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        return level.getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER);
    }

    // ---- 存档 ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (var e : cells.long2ObjectEntrySet()) {
            Cell c = e.getValue();
            if (c.empty()) continue;
            CompoundTag t = new CompoundTag();
            t.putLong("k", e.getLongKey());
            t.putInt("a", c.v[0]);
            t.putInt("w", c.v[1]);
            t.putInt("s", c.v[2]);
            t.putLong("t", c.last);
            list.add(t);
        }
        tag.put("chunks", list);
        return tag;
    }

    public static Pollution load(CompoundTag tag, HolderLookup.Provider registries) {
        Pollution p = new Pollution();
        ListTag list = tag.getList("chunks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Cell c = new Cell();
            c.v[0] = Math.max(0, t.getInt("a"));
            c.v[1] = Math.max(0, t.getInt("w"));
            c.v[2] = Math.max(0, t.getInt("s"));
            c.last = t.getLong("t");
            if (!c.empty()) p.cells.put(t.getLong("k"), c);
        }
        return p;
    }
}
