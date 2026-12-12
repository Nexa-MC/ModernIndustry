package io.github.muxue1230.mi.multiblock.world;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.MiCore;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 每维度一个的位置索引（多方块框架 4.1、8.3）：方块位置 → 结构实例编号，按区块分桶。
 * <ul>
 *   <li>任何方块变更都只做一次 O(1) 哈希查找；区块里没有结构时就是一次外层哈希未命中。</li>
 *   <li>写入存档（SavedData），但控制器是唯一的事实来源：控制器加载时以它为准修正索引。</li>
 *   <li>文件损坏或版本不符时整体丢弃，由控制器增量重建。</li>
 * </ul>
 */
public final class StructureIndex extends SavedData {
    public static final String FILE_ID = "mi_structure_index";
    private static final int FORMAT = 1;

    private final Long2ObjectOpenHashMap<Long2IntOpenHashMap> buckets = new Long2ObjectOpenHashMap<>();
    /** 反向表：实例编号 → 成员位置（不单独保存，加载时由桶重建）。 */
    private final Int2ObjectOpenHashMap<LongOpenHashSet> byId = new Int2ObjectOpenHashMap<>();
    private int nextId = 1;

    public static SavedData.Factory<StructureIndex> factory() {
        return new SavedData.Factory<>(StructureIndex::new, StructureIndex::load, null);
    }

    public int allocateId() {
        setDirty();
        return nextId++;
    }

    /** @return 位置所属结构编号；不属于任何结构时为 0 */
    public int get(long pos) {
        Long2IntOpenHashMap bucket = buckets.get(chunkKey(pos));
        return bucket == null ? 0 : bucket.get(pos);
    }

    public LongSet members(int id) {
        LongOpenHashSet set = byId.get(id);
        return set == null ? LongSets.EMPTY_SET : LongSets.unmodifiable(set);
    }

    public boolean hasStructure(int id) {
        return byId.containsKey(id);
    }

    /** 把结构的成员集合设为 positions：多余的条目删除，缺少的补上（以控制器为准修正）。 */
    public void setMembers(int id, LongCollection positions) {
        LongOpenHashSet old = byId.get(id);
        LongOpenHashSet next = new LongOpenHashSet(positions);
        if (old != null) {
            for (long p : old) if (!next.contains(p)) removeEntry(p, id);
        }
        for (long p : next) {
            int owner = get(p);
            if (owner != id) {
                if (owner != 0) {
                    // 位置被另一个结构占用：以当前（正在由控制器确认的）结构为准
                    LongOpenHashSet ownerSet = byId.get(owner);
                    if (ownerSet != null) ownerSet.remove(p);
                }
                bucket(p).put(p, id);
            }
        }
        byId.put(id, next);
        setDirty();
    }

    public void removeStructure(int id) {
        LongOpenHashSet set = byId.remove(id);
        if (set == null) return;
        for (long p : set) removeEntry(p, id);
        setDirty();
    }

    private void removeEntry(long pos, int id) {
        long ck = chunkKey(pos);
        Long2IntOpenHashMap bucket = buckets.get(ck);
        if (bucket == null) return;
        if (bucket.get(pos) == id) {
            bucket.remove(pos);
            if (bucket.isEmpty()) buckets.remove(ck);
        }
    }

    private Long2IntOpenHashMap bucket(long pos) {
        return buckets.computeIfAbsent(chunkKey(pos), k -> {
            Long2IntOpenHashMap m = new Long2IntOpenHashMap();
            m.defaultReturnValue(0);
            return m;
        });
    }

    public static long chunkKey(long blockPos) {
        return ChunkPos.asLong(BlockPos.getX(blockPos) >> 4, BlockPos.getZ(blockPos) >> 4);
    }

    public int structureCount() {
        return byId.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(MiConstants.DATA_VERSION_KEY, MiConstants.DATA_VERSION);
        tag.putInt("format", FORMAT);
        tag.putInt("next_id", nextId);
        ListTag list = new ListTag();
        for (var e : byId.int2ObjectEntrySet()) {
            CompoundTag s = new CompoundTag();
            s.putInt("id", e.getIntKey());
            s.put("members", new LongArrayTag(e.getValue().toLongArray()));
            list.add(s);
        }
        tag.put("structures", list);
        return tag;
    }

    private static StructureIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        StructureIndex index = new StructureIndex();
        io.github.muxue1230.mi.core.data.DataMigrations.migrate("structure_index", tag);
        if (tag.getInt("format") != FORMAT) {
            MiCore.LOGGER.warn("结构索引版本不符（{}），整体丢弃，将由控制器重建", tag.getInt("format"));
            index.nextId = Math.max(1, tag.getInt("next_id"));
            return index;
        }
        try {
            index.nextId = Math.max(1, tag.getInt("next_id"));
            ListTag list = tag.getList("structures", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag s = list.getCompound(i);
                int id = s.getInt("id");
                if (id <= 0) continue;
                index.nextId = Math.max(index.nextId, id + 1);
                index.setMembers(id, new LongArrayList(s.getLongArray("members")));
            }
        } catch (RuntimeException e) {
            MiCore.LOGGER.error("结构索引损坏，整体丢弃，将由控制器重建", e);
            int keep = index.nextId;
            index.buckets.clear();
            index.byId.clear();
            index.nextId = keep;
        }
        return index;
    }
}
