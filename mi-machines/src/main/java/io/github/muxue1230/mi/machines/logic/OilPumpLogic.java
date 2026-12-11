package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.world.OilReservoirs;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/**
 * 抽油机 {@code mi:oil_pump}（设施规格 6.2）：建在地下油藏上方（控制器所在区块），
 * 吃 8 kW 机械功或 LV 电，产 50 mB/s 原油；油藏采出 90% 后降到 10%。
 */
public final class OilPumpLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("oil_pump");
    public static final ReasonCode NO_RESERVOIR = ReasonCode.of("no_reservoir");

    private final long rate;
    private final double gasRatio;
    private double gasCarry;
    private long gasProduced;
    private final long power;
    private long pumped;

    public OilPumpLogic(CompoundTag p) {
        rate = p.contains("rate") ? p.getLong("rate") : 50;
        gasRatio = p.contains("gas_ratio") ? p.getDouble("gas_ratio") : 0.4;
        power = p.contains("power") ? p.getLong("power") : 8000;
    }

    @Override
    public int tickInterval() {
        return 20;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        ChunkPos cp = new ChunkPos(ctx.controllerPos());
        if (OilReservoirs.at(ctx.level(), cp) == null) {
            ctx.blocked(NO_RESERVOIR);
            return;
        }
        PortSet ports = PortSet.of(ctx);
        long want = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(rate, dt, 20);
        TemperedFluid probe = new TemperedFluid(MiFluids.CRUDE_OIL.get(), want, Temperature.AMBIENT);
        if (!PortSet.fluidsFit(ports.fluidOut, List.of(probe))) {
            ctx.blocked(ReasonCode.OUTPUT_FULL);
            ports.autoPush();
            return;
        }
        long need = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(power, dt, 20);
        EnergyMedium medium = ports.storedEnergy(EnergyMedium.MECHANICAL) >= need ? EnergyMedium.MECHANICAL
                : ports.storedEnergy(EnergyMedium.ELECTRIC) >= need ? EnergyMedium.ELECTRIC : null;
        if (medium == null) {
            ctx.blocked(ReasonCode.NO_ENERGY);
            return;
        }
        ports.drawEnergy(medium, need);
        long got = OilReservoirs.extract(ctx.level(), cp, want);
        PortSet.insertFluid(ports.fluidOut, new TemperedFluid(MiFluids.CRUDE_OIL.get(), got, Temperature.AMBIENT));
        pumped += got;
        // 伴生天然气：每 1000 mB 原油带出 gas_ratio × 1000 mB；出口装不下就放空，不卡原油
        gasCarry += got * gasRatio;
        long gas = (long) gasCarry;
        if (gas > 0) {
            TemperedFluid g = new TemperedFluid(MiFluids.NATURAL_GAS.get(), gas, Temperature.AMBIENT);
            if (PortSet.fluidsFit(ports.fluidOut, List.of(g))) {
                PortSet.insertFluid(ports.fluidOut, g);
                gasProduced += gas;
            }
            gasCarry -= gas;
        }
        ports.autoPush();
        ctx.running();
        ctx.markDirty();
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("produced", pumped);
        sink.put("gas_produced", gasProduced);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("pumped", pumped);
        tag.putLong("gas_produced", gasProduced);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        pumped = tag.getLong("pumped");
        gasProduced = tag.getLong("gas_produced");
    }
}
