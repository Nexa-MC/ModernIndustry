package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 变电站 {@code mi:substation}（设施规格 5.3，MVP 只做降压）：MV 输入口的电 → LV 输出口。
 * 容量 500 kW，效率 98%，有电时空载损耗 1 kW。
 */
public final class SubstationLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("substation");

    private final long capacity;
    private final double efficiency;
    private final long idleLoss;
    private final int tickInterval;
    private double power;

    public SubstationLogic(CompoundTag p) {
        this.capacity = p.contains("capacity") ? p.getLong("capacity") : 500_000;
        this.efficiency = p.contains("efficiency") ? p.getDouble("efficiency") : 0.98;
        this.idleLoss = p.contains("idle_loss") ? p.getLong("idle_loss") : 1_000;
        this.tickInterval = p.contains("tick_interval") ? p.getInt("tick_interval") : 2;
    }

    @Override
    public int tickInterval() {
        return tickInterval;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        List<EnergyPortBlockEntity> high = new ArrayList<>();
        List<EnergyPortBlockEntity> low = new ArrayList<>();
        for (PortInfo p : ctx.ports()) {
            if (ctx.level().getBlockEntity(p.pos()) instanceof EnergyPortBlockEntity ep) {
                if (!ep.isProducer() && ep.tier() == VoltageTier.MV) high.add(ep);
                else if (ep.isProducer() && ep.tier() == VoltageTier.LV) low.add(ep);
            }
        }
        int step = Math.min(dt, 20);
        long stored = 0;
        for (EnergyPortBlockEntity p : high) stored += p.buffer().stored();
        if (stored <= 0) {
            power = 0;
            ctx.blocked(ReasonCode.NO_ENERGY);
            ctx.setActive(false);
            return;
        }
        long idle = idleLoss * step / 20;
        long room = 0;
        for (EnergyPortBlockEntity p : low) room += p.buffer().capacity() - p.buffer().stored();
        long in = Math.min(stored - Math.min(stored, idle), Math.min(capacity * step / 20, Math.round(room / efficiency)));
        long drawn = draw(high, in + Math.min(stored, idle)) - Math.min(stored, idle);
        long out = Math.round(Math.max(0, drawn) * efficiency);
        long left = out;
        for (EnergyPortBlockEntity p : low) {
            if (left <= 0) break;
            left -= p.produce(left, 0);
        }
        power = (out - left) * 20.0 / step;
        if (power > 0) {
            ctx.running();
            ctx.setActive(true);
        } else {
            ctx.blocked(ReasonCode.OUTPUT_FULL);
            ctx.setActive(false);
        }
    }

    private static long draw(List<EnergyPortBlockEntity> ports, long joules) {
        long left = joules;
        for (EnergyPortBlockEntity p : ports) {
            if (left <= 0) break;
            left -= p.draw(left);
        }
        return joules - left;
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("power", Math.round(power));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {}

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {}
}
