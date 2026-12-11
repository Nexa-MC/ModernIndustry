package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.unit.FixedMath;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 储能站 {@code mi:battery_bank}（主规格 4.2：蓄电池组，多方块模块化扩容）。
 * <ul>
 *   <li>每段一组电池模块：容量 {@code capacity_per_segment} J，充放电功率上限 {@code rate_per_segment} W；</li>
 *   <li>电能输入口有电就充，电能输出口有空就放；同时有进有出时先放后充，相当于给电网做缓冲；</li>
 *   <li>充、放各有效率（默认 95%），往返约 90%；</li>
 *   <li>基础控制器读数是荷电状态 %（SOC），PLC 可按 SOC 切负载。</li>
 * </ul>
 */
public final class BatteryBankLogic implements StructureLogic, io.github.muxue1230.mi.machines.control.ControlReadable {
    public static final ResourceLocation TYPE = MiConstants.id("battery_bank");

    private final long capacityPerSegment;
    private final long ratePerSegment;
    private final double chargeEfficiency;
    private final double dischargeEfficiency;
    private final int tickInterval;
    private long stored;
    private long capacity;
    private double powerIn;
    private double powerOut;

    public BatteryBankLogic(CompoundTag p) {
        capacityPerSegment = p.contains("capacity_per_segment") ? p.getLong("capacity_per_segment") : 100_000_000L;
        ratePerSegment = p.contains("rate_per_segment") ? p.getLong("rate_per_segment") : 250_000L;
        chargeEfficiency = p.contains("charge_efficiency") ? p.getDouble("charge_efficiency") : 0.95;
        dischargeEfficiency = p.contains("discharge_efficiency") ? p.getDouble("discharge_efficiency") : 0.95;
        tickInterval = p.contains("tick_interval") ? p.getInt("tick_interval") : 2;
    }

    @Override
    public int tickInterval() {
        return tickInterval;
    }

    public long stored() {
        return stored;
    }

    public long capacity() {
        return capacity;
    }

    /** 荷电状态 0–100。 */
    public double soc() {
        return capacity <= 0 ? 0 : stored * 100.0 / capacity;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        int segments = Math.max(1, ctx.segmentCount());
        capacity = capacityPerSegment * segments;
        stored = Math.min(stored, capacity);
        int step = Math.min(dt, 20);
        long budget = FixedMath.mulDiv(ratePerSegment * segments, step, 20);
        List<EnergyPortBlockEntity> in = new ArrayList<>(), out = new ArrayList<>();
        for (PortInfo p : ctx.ports()) {
            if (!(ctx.level().getBlockEntity(p.pos()) instanceof EnergyPortBlockEntity ep) || ep.tier() == null) continue;
            (ep.isProducer() ? out : in).add(ep);
        }
        // 放电：输出口的空余，受功率上限和存量限制
        long room = 0;
        for (EnergyPortBlockEntity p : out) room += p.buffer().capacity() - p.buffer().stored();
        long give = Math.min(Math.min(room, budget), Math.round(stored * dischargeEfficiency));
        long sent = 0;
        for (EnergyPortBlockEntity p : out) {
            if (sent >= give) break;
            sent += p.produce(give - sent, 0);
        }
        stored -= Math.min(stored, Math.round(sent / dischargeEfficiency));
        // 充电：输入口的存量，受剩余功率和剩余容量限制
        long want = Math.min(budget - sent, (long) Math.ceil((capacity - stored) / chargeEfficiency));
        long got = 0;
        for (EnergyPortBlockEntity p : in) {
            if (got >= want) break;
            got += p.draw(want - got);
        }
        stored = Math.min(capacity, stored + Math.round(got * chargeEfficiency));
        powerOut = sent * 20.0 / step;
        powerIn = got * 20.0 / step;
        if (sent > 0 || got > 0) {
            ctx.running();
            ctx.setActive(true);
        } else {
            ctx.blocked(stored <= 0 ? ReasonCode.NO_ENERGY : ReasonCode.OUTPUT_FULL);
            ctx.setActive(false);
        }
        ctx.markDirty();
    }

    @Override
    public double controlValue() {
        return soc();
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("stored_kj", stored / 1000);
        sink.put("capacity_kj", capacity / 1000);
        sink.put("soc", Math.round(soc()));
        sink.put("power_in", Math.round(powerIn));
        sink.put("power_out", Math.round(powerOut));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("stored", stored);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        stored = tag.getLong("stored");
    }
}
