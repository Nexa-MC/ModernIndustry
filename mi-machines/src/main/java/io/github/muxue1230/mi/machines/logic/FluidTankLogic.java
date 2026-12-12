package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.capability.StructureCapability;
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
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 流体储罐 {@code mi:fluid_tank}（主规格 5.2，多方块）：容量按段数计算（每段 capacity_per_segment mB）。
 * <ul>
 *   <li>分层：最多 {@link #MAX_LAYERS} 种互不相溶的流体按密度分层（重的在下、气体在最上），共用总容量；</li>
 *   <li>出料口按高度取料：最低的出料口取最底层，越高取越上层（按各层所占的体积比例对应）；</li>
 *   <li>保温层：罐壁的工业玻璃可以换成保温层，散热按保温层占罐壁的比例降低，全换成保温层时只剩十分之一；</li>
 *   <li>加热模块：尾部模块槽装加热夹套、接 LV 能源口后，把罐内流体保持在 heater_target（默认 90 °C）以上，
 *       每个夹套最多 heater_watts（默认 2 kW）；</li>
 *   <li>安全阀：进料压力超过耐压等级时，气体按 耐压/进料压力 的比例入罐（压到耐压），其余从安全阀排掉并计入环境排放；
 *       液体几乎不可压缩，泄压只排极少量，按耐压入罐、不计泄放量。储罐照常工作，不报故障。</li>
 * </ul>
 */
public final class FluidTankLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("fluid_tank");
    /** 旧版本超压锁死用的原因码；现在超压走安全阀，留着给旧存档里的故障显示。 */
    public static final ReasonCode OVERPRESSURE = ReasonCode.of("overpressure");
    public static final int MAX_LAYERS = 4;
    private static final StructureCapability HEATING = StructureCapability.operation(MiConstants.id("heating"));

    private final long perSegment;
    private final long maxPressure;
    private final double lossPerSegment;
    private final double insulatedLoss;
    private final double heaterWatts;
    private final int heaterTarget;
    private long capacity = 1;
    /** 从下往上（密度从大到小）的各层。 */
    private final List<TemperedTank> layers = new ArrayList<>();
    /** 罐壁里保温层所占比例（成型时统计）。 */
    private double insulation;
    private double lastHeaterWatts;
    /** 安全阀累计泄放量 mB。 */
    private long vented;
    private final io.github.muxue1230.mi.machines.env.ReliefVent relief = new io.github.muxue1230.mi.machines.env.ReliefVent();

    public FluidTankLogic(CompoundTag p) {
        this.perSegment = p.contains("capacity_per_segment") ? p.getLong("capacity_per_segment") : 16 * Units.CUBIC_METER_MB;
        this.maxPressure = Units.bar(p.contains("max_pressure_bar") ? p.getDouble("max_pressure_bar") : 16);
        this.lossPerSegment = p.contains("loss_per_segment") ? p.getDouble("loss_per_segment") : 1.0;
        this.insulatedLoss = p.contains("insulated_loss_factor") ? p.getDouble("insulated_loss_factor") : 0.1;
        this.heaterWatts = p.contains("heater_watts") ? p.getDouble("heater_watts") : 2000;
        this.heaterTarget = Temperature.ofCelsius(p.contains("heater_target") ? p.getDouble("heater_target") : 90);
    }

    @Override
    public int tickInterval() {
        return 5;
    }

    // ---------------- 层 ----------------

    public long capacity() {
        return capacity;
    }

    public long totalAmount() {
        long n = 0;
        for (TemperedTank t : layers) n += t.amount();
        return n;
    }

    /** 从下往上的各层内容（只读快照）。 */
    public List<TemperedFluid> layers() {
        List<TemperedFluid> out = new ArrayList<>();
        for (TemperedTank t : layers) out.add(t.content());
        return out;
    }

    /** 罐里某种流体的量。 */
    public long amountOf(net.minecraft.world.level.material.Fluid fluid) {
        for (TemperedTank t : layers) if (t.fluid() == fluid) return t.amount();
        return 0;
    }

    private static int density(TemperedTank t) {
        FluidProperties p = FluidPropertiesManager.INSTANCE.get(t.fluid());
        return p.gaseous() ? -1 : p.density();
    }

    private void sortLayers() {
        layers.removeIf(TemperedTank::isEmpty);
        layers.sort(Comparator.comparingInt(FluidTankLogic::density).reversed());
    }

    /** 收进一份流体：同种流体并入原层，否则在层数未满时新开一层。@return 实际收下的 mB */
    public long fill(TemperedFluid f, boolean simulate) {
        if (f.isEmpty()) return 0;
        long space = capacity - totalAmount();
        if (space <= 0) return 0;
        TemperedFluid part = f.withAmount(Math.min(f.amount(), space));
        for (TemperedTank t : layers) {
            if (t.fluid() == f.fluid()) return t.fill(part, simulate);
        }
        if (layers.size() >= MAX_LAYERS) return 0;
        if (simulate) return part.amount();
        TemperedTank t = new TemperedTank(capacity);
        long n = t.fill(part, false);
        layers.add(t);
        sortLayers();
        return n;
    }

    /** 某个高度比例（0 = 罐底，1 = 罐顶）对应的层：按各层体积从下往上累计。 */
    private TemperedTank layerAt(double frac) {
        if (layers.isEmpty()) return null;
        long total = totalAmount();
        long cum = 0;
        for (TemperedTank t : layers) {
            cum += t.amount();
            if (cum >= frac * total) return t;
        }
        return layers.getLast();
    }

    private void resize(int segments) {
        long cap = io.github.muxue1230.mi.api.unit.FixedMath.mul(Math.max(1, segments), perSegment);
        if (capacity == cap) return;
        capacity = cap;
        List<TemperedFluid> old = layers();
        layers.clear();
        for (TemperedFluid f : old) fill(f, false);
    }

    @Override
    public void onFormed(StructureContext ctx) {
        resize(ctx.segmentCount());
        int glass = ctx.memberCount(MiBlocks.INDUSTRIAL_GLASS.get());
        int ins = ctx.memberCount(MiBlocks.INSULATION.get());
        insulation = glass + ins == 0 ? 0 : ins / (double) (glass + ins);
    }

    /** 罐壁里保温层的比例。 */
    public double insulation() {
        return insulation;
    }

    public double lastHeaterWatts() {
        return lastHeaterWatts;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        resize(ctx.segmentCount());
        List<FluidPortBlockEntity> in = new ArrayList<>();
        List<FluidPortBlockEntity> out = new ArrayList<>();
        List<Integer> outY = new ArrayList<>();
        List<EnergyPortBlockEntity> energy = new ArrayList<>();
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (PortInfo p : ctx.ports()) {
            var be = ctx.level().getBlockEntity(p.pos());
            if (be instanceof EnergyPortBlockEntity ep) energy.add(ep);
            if (!(be instanceof FluidPortBlockEntity fp)) continue;
            minY = Math.min(minY, p.pos().getY());
            maxY = Math.max(maxY, p.pos().getY());
            if (p.role() == PortRole.INPUT) in.add(fp);
            else if (p.role() == PortRole.OUTPUT) {
                out.add(fp);
                outY.add(p.pos().getY());
            }
        }
        boolean moved = false;
        for (FluidPortBlockEntity p : in) {
            TemperedFluid c = p.tank().content();
            if (c.isEmpty()) continue;
            if (c.pressure() > maxPressure) {
                long n = relieve(ctx, p, c);
                if (n > 0) moved = true;
                continue;
            }
            long n = fill(c, false);
            if (n > 0) {
                p.tank().drain(null, n, false);
                moved = true;
            }
        }
        for (int i = 0; i < out.size(); i++) {
            double frac = maxY > minY ? (outY.get(i) - minY) / (double) (maxY - minY) : 0;
            TemperedTank layer = layerAt(frac);
            if (layer == null) break;
            FluidPortBlockEntity p = out.get(i);
            long n = p.tank().fill(layer.content(), false);
            if (n > 0) {
                layer.drain(null, n, false);
                p.autoPush();
                moved = true;
            }
        }
        sortLayers();
        thermal(ctx, energy, dt);
        ctx.setActive(moved);
        // 泄放时储罐照常收发料，状态仍是运行；泄放量看数据点 vented
        if (moved) ctx.running();
        else ctx.idle();
        ctx.markDirty();
    }

    /**
     * 安全阀：把进料口里超压的流体压到耐压再入罐。气体按 耐压/进料压力 折算，入罐 n mB 要从进料口取
     * n × 进料压力/耐压 mB，差额从安全阀排掉；罐满收不下时不取料，也就不排。@return 消耗的进料 mB
     */
    private long relieve(StructureContext ctx, FluidPortBlockEntity port, TemperedFluid c) {
        boolean gas = FluidPropertiesManager.INSTANCE.get(c.fluid()).gaseous();
        long keep = gas ? Math.max(1, (long) Math.floor(c.amount() * (double) maxPressure / c.pressure())) : c.amount();
        long n = fill(c.withAmount(keep).withPressure(maxPressure), false);
        if (n <= 0) return 0;
        long used = gas ? Math.min(c.amount(), (long) Math.ceil(n * (double) c.pressure() / maxPressure)) : n;
        port.tank().drain(null, used, false);
        long out = used - n;
        if (out > 0) {
            vented += out;
            relief.vent(ctx.level(), port.getBlockPos(), c.fluid(), out);
        }
        return used;
    }

    /** 安全阀累计泄放量 mB。 */
    public long vented() {
        return vented;
    }

    /** 散热（保温层降低）与加热夹套。 */
    private void thermal(StructureContext ctx, List<EnergyPortBlockEntity> energy, int dt) {
        lastHeaterWatts = 0;
        long total = totalAmount();
        if (total <= 0) return;
        double loss = lossPerSegment * Math.max(1, ctx.segmentCount()) * (1 - insulation * (1 - insulatedLoss));
        long jackets = ctx.capabilities().getOrZero(HEATING);
        double heater = 0;
        if (jackets > 0 && !energy.isEmpty()) {
            boolean cold = false;
            for (TemperedTank t : layers) cold |= t.temperature() < heaterTarget;
            if (cold) {
                long want = (long) Math.ceil(heaterWatts * jackets * dt / 20.0);
                long got = 0;
                for (EnergyPortBlockEntity ep : energy) {
                    if (got >= want) break;
                    got += ep.buffer().extract(want - got, false);
                }
                heater = got * 20.0 / Math.max(1, dt);
            }
        }
        lastHeaterWatts = heater;
        for (TemperedTank t : layers) {
            double share = t.amount() / (double) total;
            FluidProperties props = FluidPropertiesManager.INSTANCE.get(t.fluid());
            int next = FluidThermal.coolTowardsAmbient(t.temperature(), Temperature.AMBIENT, t.amount(), props,
                    loss * share, heater * share, dt);
            // 加热只到设定温度为止
            if (heater > 0 && t.temperature() <= heaterTarget) next = Math.min(next, Math.max(heaterTarget, t.temperature()));
            t.setTemperature(next);
        }
    }

    @Override
    public void onDismantled(StructureContext ctx, DropSink drops) {
        for (TemperedTank t : layers) {
            if (!t.isEmpty()) drops.fluid(t.fluid(), t.amount(), t.temperature());
        }
        layers.clear();
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("amount", totalAmount());
        sink.put("capacity", capacity);
        sink.put("layers", layers.size());
        if (!layers.isEmpty()) sink.put("temperature", Temperature.toCelsius(layers.getFirst().temperature()));
        if (insulation > 0) sink.put("insulation", Math.round(insulation * 100));
        if (lastHeaterWatts > 0) sink.put("heater_w", Math.round(lastHeaterWatts));
        if (vented > 0) sink.put("vented", vented);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("capacity", capacity);
        ListTag list = new ListTag();
        for (TemperedTank t : layers) list.add(t.save());
        tag.put("layers", list);
        tag.putDouble("insulation", insulation);
        tag.putLong("vented", vented);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        capacity = Math.max(1, tag.getLong("capacity"));
        layers.clear();
        if (tag.contains("layers")) {
            for (Tag x : tag.getList("layers", Tag.TAG_COMPOUND)) {
                TemperedTank t = new TemperedTank(capacity);
                t.load((CompoundTag) x);
                if (!t.isEmpty()) layers.add(t);
            }
        } else if (tag.contains("tank")) {
            // 旧存档：单一流体
            TemperedTank t = new TemperedTank(capacity);
            t.load(tag.getCompound("tank"));
            if (!t.isEmpty()) layers.add(t);
        }
        insulation = tag.getDouble("insulation");
        vented = tag.getLong("vented");
        sortLayers();
    }
}
