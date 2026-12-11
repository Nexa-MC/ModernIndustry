package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.DropSink;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.logistics.fluid.FluidThermal;
import io.github.muxue1230.mi.logistics.fluid.TemperedTank;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 流体储罐 {@code mi:fluid_tank}（主规格 5.2，多方块）：容量按段数计算（每段 capacity_per_segment mB），
 * 进料口的流体收进罐里，出料口从罐里补满。罐体按散热系数向环境散热；流体压力超过耐压等级则罐体报故障、拒收。
 */
public final class FluidTankLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("fluid_tank");
    public static final ReasonCode OVERPRESSURE = ReasonCode.of("overpressure");

    private final long perSegment;
    private final long maxPressure;
    private final double lossPerSegment;
    private TemperedTank tank = new TemperedTank(0);

    public FluidTankLogic(CompoundTag p) {
        this.perSegment = p.contains("capacity_per_segment") ? p.getLong("capacity_per_segment") : 16 * Units.CUBIC_METER_MB;
        this.maxPressure = Units.bar(p.contains("max_pressure_bar") ? p.getDouble("max_pressure_bar") : 16);
        this.lossPerSegment = p.contains("loss_per_segment") ? p.getDouble("loss_per_segment") : 1.0;
    }

    @Override
    public int tickInterval() {
        return 5;
    }

    public TemperedTank tank() {
        return tank;
    }

    private void resize(int segments) {
        long cap = io.github.muxue1230.mi.api.unit.FixedMath.mul(Math.max(1, segments), perSegment);
        if (tank.capacity() == cap) return;
        TemperedTank t = new TemperedTank(cap);
        if (!tank.isEmpty()) t.fill(tank.content(), false);
        tank = t;
    }

    @Override
    public void onFormed(StructureContext ctx) {
        resize(ctx.segmentCount());
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        resize(ctx.segmentCount());
        List<FluidPortBlockEntity> in = new ArrayList<>();
        List<FluidPortBlockEntity> out = new ArrayList<>();
        for (PortInfo p : ctx.ports()) {
            if (!(ctx.level().getBlockEntity(p.pos()) instanceof FluidPortBlockEntity fp)) continue;
            if (p.role() == PortRole.INPUT) in.add(fp);
            else if (p.role() == PortRole.OUTPUT) out.add(fp);
        }
        boolean moved = false;
        for (FluidPortBlockEntity p : in) {
            TemperedFluid c = p.tank().content();
            if (c.isEmpty()) continue;
            if (c.pressure() > maxPressure) {
                ctx.fault(OVERPRESSURE);
                ctx.markDirty();
                return;
            }
            long n = tank.fill(c, false);
            if (n > 0) {
                p.tank().drain(null, n, false);
                moved = true;
            }
        }
        if (!tank.isEmpty()) {
            for (FluidPortBlockEntity p : out) {
                long n = p.tank().fill(tank.content(), false);
                if (n > 0) {
                    tank.drain(null, n, false);
                    p.autoPush();
                    moved = true;
                }
            }
            FluidProperties props = FluidPropertiesManager.INSTANCE.get(tank.fluid());
            tank.setTemperature(FluidThermal.coolTowardsAmbient(tank.temperature(), Temperature.AMBIENT, tank.amount(), props,
                    lossPerSegment * Math.max(1, ctx.segmentCount()), 0, dt));
        }
        ctx.setActive(moved);
        if (moved) ctx.running();
        else ctx.idle();
        ctx.markDirty();
    }

    @Override
    public void onDismantled(StructureContext ctx, DropSink drops) {
        if (!tank.isEmpty()) drops.fluid(tank.fluid(), tank.amount(), tank.temperature());
        tank = new TemperedTank(tank.capacity());
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("amount", tank.amount());
        sink.put("capacity", tank.capacity());
        sink.put("temperature", Temperature.toCelsius(tank.temperature()));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("capacity", tank.capacity());
        tag.put("tank", tank.save());
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        tank = new TemperedTank(Math.max(1, tag.getLong("capacity")));
        tank.load(tag.getCompound("tank"));
    }
}
