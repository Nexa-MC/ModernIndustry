package io.github.muxue1230.mi.energy;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.EnergyPort;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * 焦耳记账的能量缓冲，带每 tick 进出上限。设施的能源口、蓄电池组和并网变流器都用它做内部存储。
 */
public class EnergyBuffer implements EnergyPort {
    private final EnergyMedium medium;
    private final @Nullable VoltageTier tier;
    private final long capacity;
    private final long maxInsertPerTick;
    private final long maxExtractPerTick;
    private long stored;
    private long insertedThisTick;
    private long extractedThisTick;

    public EnergyBuffer(EnergyMedium medium, @Nullable VoltageTier tier, long capacity, long maxInsertPerTick, long maxExtractPerTick) {
        if (capacity < 0 || maxInsertPerTick < 0 || maxExtractPerTick < 0) throw new IllegalArgumentException("negative limit");
        this.medium = medium;
        this.tier = tier;
        this.capacity = capacity;
        this.maxInsertPerTick = maxInsertPerTick;
        this.maxExtractPerTick = maxExtractPerTick;
    }

    @Override public EnergyMedium medium() { return medium; }
    @Override public @Nullable VoltageTier tier() { return tier; }

    public long stored() { return stored; }
    public long capacity() { return capacity; }

    /** 每个求解周期开始时调用，重置本 tick 的进出计数。 */
    public void resetTick() {
        insertedThisTick = 0;
        extractedThisTick = 0;
    }

    @Override
    public long acceptable() {
        return Math.max(0, Math.min(capacity - stored, maxInsertPerTick - insertedThisTick));
    }

    @Override
    public long available() {
        return Math.max(0, Math.min(stored, maxExtractPerTick - extractedThisTick));
    }

    @Override
    public long insert(long joules, boolean simulate) {
        long n = Math.min(Math.max(0, joules), acceptable());
        if (!simulate) {
            stored += n;
            insertedThisTick += n;
        }
        return n;
    }

    @Override
    public long extract(long joules, boolean simulate) {
        long n = Math.min(Math.max(0, joules), available());
        if (!simulate) {
            stored -= n;
            extractedThisTick += n;
        }
        return n;
    }

    public void save(CompoundTag tag) {
        tag.putLong("energy", stored);
    }

    public void load(CompoundTag tag) {
        stored = Math.max(0, Math.min(capacity, tag.getLong("energy")));
    }
}
