package io.github.muxue1230.mi.core.machine;

import io.github.muxue1230.mi.api.machine.DataPointSink;
import net.minecraft.nbt.CompoundTag;

/**
 * 设备磨损（主规格 8.1，12-09 修订）：正常运行按部件寿命磨损（颚板按次数、内衬按运行时间）；
 * 超温、超压、过载等异常工况按严重度额外加速损耗。磨尽后停机，需要更换或维修。
 * 损耗程度作为数据点暴露给 PLC，便于玩家编写联锁保护。
 */
public final class WearState {
    private final String name;
    private final long capacity;
    private long damage;

    /**
     * @param name     部件名（数据点名前缀），例如 "lining"
     * @param capacity 严重度 1.0 下可承受的异常 tick 数
     */
    public WearState(String name, long capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be > 0");
        this.name = name;
        this.capacity = capacity;
    }

    /**
     * 正常运行的磨损（规格 12-09 改为正常工况也磨损）：units 按部件自己的计量，例如颚板按破碎次数、内衬按运行 tick。
     *
     * @return 本次是否把部件磨尽
     */
    public boolean applyNormal(long units) {
        if (units <= 0 || isWornOut()) return false;
        damage = Math.min(capacity, damage + units);
        return isWornOut();
    }

    /**
     * 记录一段异常工况（在正常磨损之外按严重度额外损耗）。severity ≤ 0 表示工况正常，不产生损耗。
     *
     * @return 本次是否把部件磨尽
     */
    public boolean applyAbnormal(double severity, int ticks) {
        if (severity <= 0 || ticks <= 0 || isWornOut()) return false;
        long add = Math.max(1, Math.round(severity * ticks));
        damage = Math.min(capacity, damage + add);
        return isWornOut();
    }

    /** 由超出值和允许值计算严重度：未越界返回 0。 */
    public static double severity(long value, long limit) {
        if (limit <= 0 || value <= limit) return 0;
        return (double) value / limit;
    }

    public String name() {
        return name;
    }

    public long capacity() {
        return capacity;
    }

    public boolean isWornOut() {
        return damage >= capacity;
    }

    /** 剩余寿命 0..1。 */
    public double remaining() {
        return 1.0 - (double) damage / capacity;
    }

    public void repair() {
        damage = 0;
    }

    public long damage() {
        return damage;
    }

    public void writeDataPoints(DataPointSink sink) {
        sink.put(name + ".remaining", remaining());
        sink.put(name + ".worn_out", isWornOut());
    }

    public void save(CompoundTag tag) {
        tag.putLong(name + "_wear", damage);
    }

    public void load(CompoundTag tag) {
        damage = Math.min(capacity, Math.max(0, tag.getLong(name + "_wear")));
    }
}
