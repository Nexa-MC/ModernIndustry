package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.logistics.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.List;

/**
 * 汽轮发电机组 {@code mi:steam_turbine}（设施规格 5.2）：蒸汽 → 轴功 → 电。
 * <ul>
 *   <li>每个叶片级每秒可通 100 mB 蒸汽；效率 24% + 2% × 级数，低压蒸汽再 ×0.8；发电机 95%；</li>
 *   <li>高压过热蒸汽 1 mB = 3 kJ，低压蒸汽 1 mB = 2 kJ（可用焓降）；</li>
 *   <li>输出口（MV 电或机械轴）存满时，内置调速阀自动减少进汽，不浪费蒸汽；</li>
 *   <li>冷凝水 90% 回到流体出口（满了就排掉）。</li>
 * </ul>
 */
public final class SteamTurbineLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("steam_turbine");
    private static final long HP_JOULES_PER_MB = 3_000;
    private static final long LP_JOULES_PER_MB = 2_000;

    private final double flowPerStage;
    private final double baseEfficiency;
    private final double stageEfficiency;
    private final double lowPressureFactor;
    private final double generatorEfficiency;
    private final double ratedRpm;
    private final double condensate;
    private final int tickInterval;

    private double rpm;
    private double power;
    private double flow;
    /** 不足 1 mB 的进汽留到下次。 */
    private double steamCarry;

    public SteamTurbineLogic(CompoundTag p) {
        this.flowPerStage = p.contains("flow_per_stage") ? p.getDouble("flow_per_stage") : 100;
        this.baseEfficiency = p.contains("base_efficiency") ? p.getDouble("base_efficiency") : 0.24;
        this.stageEfficiency = p.contains("stage_efficiency") ? p.getDouble("stage_efficiency") : 0.02;
        this.lowPressureFactor = p.contains("low_pressure_factor") ? p.getDouble("low_pressure_factor") : 0.8;
        this.generatorEfficiency = p.contains("generator_efficiency") ? p.getDouble("generator_efficiency") : 0.95;
        this.ratedRpm = p.contains("rated_rpm") ? p.getDouble("rated_rpm") : 3000;
        this.condensate = p.contains("condensate") ? p.getDouble("condensate") : 0.9;
        this.tickInterval = p.contains("tick_interval") ? p.getInt("tick_interval") : 4;
    }

    @Override
    public int tickInterval() {
        return tickInterval;
    }

    /** 当前效率（蒸汽 → 轴功，高压蒸汽）。 */
    public double efficiency(int stages) {
        return baseEfficiency + stageEfficiency * stages;
    }

    public double power() {
        return power;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        ServerLevel level = ctx.level();
        List<FluidPortBlockEntity> in = new ArrayList<>();
        List<FluidPortBlockEntity> out = new ArrayList<>();
        List<EnergyPortBlockEntity> electric = new ArrayList<>();
        List<EnergyPortBlockEntity> shaft = new ArrayList<>();
        for (PortInfo p : ctx.ports()) {
            var be = level.getBlockEntity(p.pos());
            if (be instanceof FluidPortBlockEntity fp) {
                if (p.role() == PortRole.INPUT) in.add(fp);
                else if (p.role() == PortRole.OUTPUT || p.role() == PortRole.BYPRODUCT) out.add(fp);
            } else if (be instanceof EnergyPortBlockEntity ep && ep.isProducer()) {
                (ep.medium().equals(EnergyMedium.MECHANICAL) ? shaft : electric).add(ep);
            }
        }
        int step = Math.min(dt, 20);
        int stages = Math.max(1, ctx.segmentCount());
        double eff = efficiency(stages);

        // 选进汽：高压优先
        Fluid steam = null;
        long available = 0;
        for (Fluid f : new Fluid[]{MiFluids.HIGH_PRESSURE_STEAM.get(), MiFluids.LOW_PRESSURE_STEAM.get()}) {
            long n = 0;
            for (FluidPortBlockEntity p : in) if (p.tank().fluid() == f) n += p.tank().amount();
            if (n > 0) {
                steam = f;
                available = n;
                break;
            }
        }
        double shaftPerMb = steam == MiFluids.HIGH_PRESSURE_STEAM.get() ? HP_JOULES_PER_MB * eff : LP_JOULES_PER_MB * lowPressureFactor * eff;

        // 输出口还能收多少（电口按发电机效率折算回轴功）
        double room = 0;
        for (EnergyPortBlockEntity p : electric) room += (p.buffer().capacity() - p.buffer().stored()) / generatorEfficiency;
        for (EnergyPortBlockEntity p : shaft) room += p.buffer().capacity() - p.buffer().stored();

        double maxFlow = flowPerStage * stages * step / 20.0;
        double want = Math.min(maxFlow, room / shaftPerMb) + steamCarry;
        long take = steam == null ? 0 : Math.min(available, (long) Math.floor(want));

        if (electric.isEmpty() && shaft.isEmpty()) {
            stop(ctx, ReasonCode.OUTPUT_FULL);
            return;
        }
        if (steam == null) {
            stop(ctx, ReasonCode.MISSING_INPUT);
            if (rpm == 0) ctx.idle();
            return;
        }
        if (take <= 0 && room < shaftPerMb) {
            stop(ctx, ReasonCode.OUTPUT_FULL);
            return;
        }
        steamCarry = Math.max(0, want - take);
        if (steamCarry > 1) steamCarry = 0; // 只留小数部分，避免进汽口断供时积累
        long left = take;
        for (FluidPortBlockEntity p : in) {
            if (left <= 0) break;
            if (p.tank().fluid() == steam) left -= p.tank().drain(steam, left, false).amount();
        }
        long used = take - left;
        double shaftJoules = used * shaftPerMb;
        double remaining = shaftJoules;
        for (EnergyPortBlockEntity p : electric) {
            if (remaining <= 0) break;
            long accepted = p.produce(Math.round(remaining * generatorEfficiency), ratedRpm);
            remaining -= accepted / generatorEfficiency;
        }
        for (EnergyPortBlockEntity p : shaft) {
            if (remaining <= 0) break;
            remaining -= p.produce(Math.round(remaining), ratedRpm);
        }
        long water = Math.round(used * condensate);
        for (FluidPortBlockEntity p : out) {
            if (water <= 0) break;
            water -= p.tank().fill(Fluids.WATER, water, Temperature.ofCelsius(40), false);
        }
        for (FluidPortBlockEntity p : out) p.autoPush();

        flow = used * 20.0 / step;
        power = (shaftJoules - Math.max(0, remaining)) * 20.0 / step;
        rpm = used > 0 ? ratedRpm : 0;
        if (used > 0) {
            ctx.running();
            ctx.setActive(true);
        } else {
            stop(ctx, ReasonCode.OUTPUT_FULL);
        }
        ctx.markDirty();
    }

    private void stop(StructureContext ctx, ReasonCode reason) {
        rpm = 0;
        power = 0;
        flow = 0;
        ctx.blocked(reason);
        ctx.setActive(false);
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("rpm", Math.round(rpm));
        sink.put("power", Math.round(power));
        sink.put("steam_flow", Math.round(flow));
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble("rpm", rpm);
        tag.putDouble("steam_carry", steamCarry);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        rpm = tag.getDouble("rpm");
        steamCarry = tag.getDouble("steam_carry");
    }
}
