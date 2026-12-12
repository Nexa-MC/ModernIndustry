package io.github.muxue1230.mi.core.data;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.MiCore;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

/**
 * 存档数据版本迁移链（多方块框架 8.4）：每类数据（控制器、结构索引……）按 {@code mi_data_version}
 * 从旧版本一步步迁到当前 {@link MiConstants#DATA_VERSION}。每一步是 vN → vN+1 的一个函数，
 * 缺的步骤视为无变化。存档版本比当前新（降级）时不改数据，只记一条警告。
 */
public final class DataMigrations {
    /** 一步迁移：原地修改标签。 */
    @FunctionalInterface
    public interface Step {
        void apply(CompoundTag tag);
    }

    private static final Map<String, Map<Integer, Step>> STEPS = new HashMap<>();

    private DataMigrations() {}

    /** 注册 kind 类数据从 from 版本迁到 from + 1 的步骤。 */
    public static synchronized void register(String kind, int from, Step step) {
        STEPS.computeIfAbsent(kind, k -> new HashMap<>()).put(from, step);
    }

    /** 迁到 target 版本（测试用）；返回迁移前的版本。没有版本号的旧数据按 v1 处理。 */
    public static int migrate(String kind, CompoundTag tag, int target) {
        int from = tag.contains(MiConstants.DATA_VERSION_KEY) ? tag.getInt(MiConstants.DATA_VERSION_KEY) : 1;
        if (from > target) {
            MiCore.LOGGER.warn("{} 数据版本 v{} 比当前 v{} 新（降级加载），按原样读取", kind, from, target);
            return from;
        }
        Map<Integer, Step> chain = STEPS.getOrDefault(kind, Map.of());
        for (int v = from; v < target; v++) {
            Step s = chain.get(v);
            if (s != null) s.apply(tag);
        }
        tag.putInt(MiConstants.DATA_VERSION_KEY, target);
        return from;
    }

    /** 迁到当前版本。 */
    public static int migrate(String kind, CompoundTag tag) {
        return migrate(kind, tag, MiConstants.DATA_VERSION);
    }
}
