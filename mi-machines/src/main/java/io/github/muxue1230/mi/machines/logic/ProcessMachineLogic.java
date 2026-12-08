package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.DropSink;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.multiblock.SuspendReason;
import io.github.muxue1230.mi.api.process.ProcessEnvironment;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;
import io.github.muxue1230.mi.core.machine.WearState;
import io.github.muxue1230.mi.logistics.fluid.TemperedFluid;
import io.github.muxue1230.mi.process.MiProcess;
import io.github.muxue1230.mi.process.ProcessEvaluator;
import io.github.muxue1230.mi.process.ProcessProgress;
import io.github.muxue1230.mi.process.ProcessRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 通用加工设施逻辑 {@code mi:process_machine}（主规格 6.3）：大多数「按配方加工」的设施只写结构 JSON 和配方，
 * 不写代码。
 * <ul>
 *   <li>从输入端口取料，按 {@code mi:process} 配方加工，产物放进输出端口，输出口自动推给相邻容器；</li>
 *   <li>可选热模型（见 {@link ThermalModel}）：燃料预热、放热反应维持炉温、超温磨损内衬；</li>
 *   <li>模块化结构可按段数并行（例如焦炉每个炉室一批）。</li>
 * </ul>
 * 结构 JSON 的 parameters：
 * <pre>{@code
 * "parameters": {
 *   "process": "mi:blast_furnace",
 *   "parallel": 1,                  // 每次最多同时做几批
 *   "parallel_per_segment": false,  // true 时并行批数 = 段数
 *   "tick_interval": 10,
 *   "thermal": { ... }
 * }
 * }</pre>
 * 投料在一批开始时扣除；产物在完成时放入输出口，放不下则停在「出料满」等待（不丢产物、不再进料）。
 */
public final class ProcessMachineLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("process_machine");
    public static final ReasonCode PREHEATING = ReasonCode.of("preheating");
    private static final long AMBIENT_PRESSURE = Units.bar(1.01325);

    private final ResourceLocation process;
    private final int parallel;
    private final boolean parallelPerSegment;
    private final int tickInterval;
    private final @Nullable ThermalModel thermal;
    private final @Nullable WearState lining;

    private final ProcessProgress progress = new ProcessProgress();
    private int batches;
    private boolean finished;
    private double kelvin = ThermalModel.AMBIENT_K;
    private double heatBuffer;

    public ProcessMachineLogic(CompoundTag p) {
        ResourceLocation proc = ResourceLocation.tryParse(p.getString("process"));
        this.process = proc != null ? proc : MiConstants.id("none");
        this.parallel = Math.max(1, p.contains("parallel") ? p.getInt("parallel") : 1);
        this.parallelPerSegment = p.getBoolean("parallel_per_segment");
        this.tickInterval = p.contains("tick_interval") ? p.getInt("tick_interval") : 4;
        this.thermal = p.contains("thermal") ? ThermalModel.parse(p.getCompound("thermal")) : null;
        this.lining = thermal != null && thermal.liningTicks() > 0 ? new WearState("lining", thermal.liningTicks()) : null;
    }

    @Override
    public int tickInterval() {
        return tickInterval;
    }

    public int temperature() {
        return Temperature.ofKelvin(kelvin);
    }

    /** 测试与调试用：直接设定炉温。 */
    public void setTemperature(int deciKelvin) {
        kelvin = Temperature.toKelvin(deciKelvin);
    }

    public ProcessProgress progress() {
        return progress;
    }

    private int maxBatches(StructureContext ctx) {
        return parallelPerSegment ? Math.max(1, ctx.segmentCount()) : parallel;
    }

    // ---------------- tick ----------------

    @Override
    public void tick(StructureContext ctx, int dt) {
        if (lining != null && lining.isWornOut()) {
            ctx.fault(ReasonCode.WORN_OUT);
            ctx.setActive(false);
            return;
        }
        PortSet ports = PortSet.of(ctx);
        RecipeManager rm = ctx.level().getRecipeManager();
        int k = maxBatches(ctx);
        double seconds = dt / 20.0;

        ProcessRecipe current = currentRecipe(rm);
        if (progress.recipeId() != null && current == null) resetBatch(); // 配方被数据包删除

        // 没有在做的批次：找一条投料齐全的配方
        ProcessRecipe startable = null;
        int startBatches = 0;
        ReasonCode blockReason = null;
        boolean wantHeat = current != null;
        if (current == null) {
            Env env = env(ctx);
            for (RecipeHolder<ProcessRecipe> h : recipes(rm)) {
                ProcessRecipe r = h.value();
                int n = availableBatches(r, ports, k);
                if (n <= 0) continue;
                wantHeat = true;
                ProcessEvaluator.Check check = ProcessEvaluator.check(r, env);
                if (!check.ok()) {
                    if (blockReason == null) blockReason = check.reason();
                    continue;
                }
                startable = r;
                startBatches = n;
                progress.select(h.id());
                break;
            }
        }

        if (startable != null) {
            consumeInputs(startable, ports, startBatches);
            batches = startBatches;
            finished = false;
            current = startable;
            ctx.markDirty();
        }

        // 先投料再烧燃料：同一种物品既是原料又是燃料时（高炉的焦炭），优先保证配方用量
        double scale = thermal != null && thermal.scaleWithSegments() ? k : 1;
        if (thermal != null) heat(ports, seconds, scale, wantHeat);

        if (current == null) {
            ctx.setActive(false);
            if (blockReason != null) ctx.blocked(blockReason == ReasonCode.TEMPERATURE_LOW && thermal != null ? PREHEATING : blockReason);
            else if (thermal != null && kelvin > ThermalModel.AMBIENT_K + 1) ctx.blocked(ReasonCode.MISSING_INPUT);
            else ctx.idle();
            ports.autoPush();
            return;
        }

        if (!finished) {
            ProcessEvaluator.Check check = ProcessEvaluator.check(current, env(ctx));
            if (!check.ok()) {
                ctx.blocked(check.reason());
                ctx.setActive(false);
                ports.autoPush();
                return;
            }
            double before = progress.progress();
            int done = progress.advance(dt, check.speed(), current.duration());
            double advanced = done > 0 ? current.duration() - before : progress.progress() - before;
            if (thermal != null && current.heat() > 0) {
                kelvin += current.heat() * batches * Math.min(1.0, advanced / current.duration()) / (thermal.heatCapacity() * scale);
            }
            if (done > 0) finished = true;
            ctx.running();
            ctx.setActive(true);
        }

        if (finished) {
            if (output(current, ports, ctx.level().getRandom())) {
                resetBatch();
                ctx.running();
            } else {
                ctx.blocked(ReasonCode.OUTPUT_FULL);
            }
        }
        ctx.markDirty();
        ports.autoPush();
    }

    private void resetBatch() {
        progress.reset();
        batches = 0;
        finished = false;
    }

    private @Nullable ProcessRecipe currentRecipe(RecipeManager rm) {
        ResourceLocation id = progress.recipeId();
        if (id == null || batches <= 0) return null;
        return rm.byKey(id).map(h -> h.value() instanceof ProcessRecipe pr ? pr : null).orElse(null);
    }

    private List<RecipeHolder<ProcessRecipe>> recipes(RecipeManager rm) {
        List<RecipeHolder<ProcessRecipe>> out = new ArrayList<>();
        for (RecipeHolder<ProcessRecipe> h : rm.getAllRecipesFor(MiProcess.TYPE.get())) {
            if (h.value().process().equals(process)) out.add(h);
        }
        out.sort(Comparator.comparingInt((RecipeHolder<ProcessRecipe> h) -> -h.value().priority()).thenComparing(h -> h.id().toString()));
        return out;
    }

    // ---------------- 投料 ----------------

    /** 投料够做几批（≤ max）。 */
    static int availableBatches(ProcessRecipe r, PortSet ports, int max) {
        int n = max;
        for (ProcessRecipe.ItemInput in : r.itemInputs()) {
            n = Math.min(n, ports.countItems(in.ingredient()) / in.count());
            if (n <= 0) return 0;
        }
        for (ProcessRecipe.FluidInput in : r.fluidInputs()) {
            n = (int) Math.min(n, ports.countFluid(in.fluid(), in::acceptsTemperature) / in.amount());
            if (n <= 0) return 0;
        }
        return n;
    }

    private static void consumeInputs(ProcessRecipe r, PortSet ports, int n) {
        for (ProcessRecipe.ItemInput in : r.itemInputs()) ports.extractItems(in.ingredient(), in.count() * n);
        for (ProcessRecipe.FluidInput in : r.fluidInputs()) ports.extractFluid(in.fluid(), in.amount() * n, in::acceptsTemperature);
    }

    // ---------------- 出料 ----------------

    private boolean output(ProcessRecipe r, PortSet ports, RandomSource random) {
        List<ItemStack> main = new ArrayList<>();
        List<ItemStack> by = new ArrayList<>();
        for (ProcessRecipe.ItemOutput o : r.itemOutputs()) {
            int count = 0;
            for (int i = 0; i < batches; i++) {
                if (o.chance() >= 1f || random.nextFloat() < o.chance()) count += o.stack().getCount();
            }
            if (count <= 0) continue;
            ItemStack s = o.stack().copyWithCount(count);
            (o.byproduct() ? by : main).add(s);
        }
        List<TemperedFluid> fMain = new ArrayList<>();
        List<TemperedFluid> fBy = new ArrayList<>();
        for (ProcessRecipe.FluidOutput o : r.fluidOutputs()) {
            (o.byproduct() ? fBy : fMain).add(new TemperedFluid(o.fluid(), o.amount() * batches, o.temperature()));
        }
        // 主产物与副产物可能共用出料口：合并后一起模拟
        boolean sharedItems = ports.itemTargets(true) == ports.itemTargets(false);
        boolean sharedFluids = ports.fluidTargets(true) == ports.fluidTargets(false);
        if (sharedItems) {
            List<ItemStack> all = new ArrayList<>(main);
            all.addAll(by);
            if (!PortSet.itemsFit(ports.itemTargets(false), all)) return false;
        } else if (!PortSet.itemsFit(ports.itemTargets(false), main) || !PortSet.itemsFit(ports.itemTargets(true), by)) {
            return false;
        }
        if (sharedFluids) {
            List<TemperedFluid> all = new ArrayList<>(fMain);
            all.addAll(fBy);
            if (!PortSet.fluidsFit(ports.fluidTargets(false), all)) return false;
        } else if (!PortSet.fluidsFit(ports.fluidTargets(false), fMain) || !PortSet.fluidsFit(ports.fluidTargets(true), fBy)) {
            return false;
        }
        for (ItemStack s : main) PortSet.insertItem(ports.itemTargets(false), s);
        for (ItemStack s : by) PortSet.insertItem(ports.itemTargets(true), s);
        for (TemperedFluid f : fMain) PortSet.insertFluid(ports.fluidTargets(false), f);
        for (TemperedFluid f : fBy) PortSet.insertFluid(ports.fluidTargets(true), f);
        return true;
    }

    // ---------------- 热 ----------------

    private void heat(PortSet ports, double seconds, double scale, boolean wantHeat) {
        ThermalModel t = thermal;
        if (t == null) return;
        kelvin = t.cool(kelvin, seconds, scale);
        if (wantHeat && kelvin < t.target() && t.maxHeating() > 0) {
            double capacity = t.heatCapacity() * scale;
            double need = (t.target() - kelvin) * capacity;
            double budget = t.maxHeating() * scale * seconds;
            double want = Math.min(need, budget);
            while (heatBuffer < want && burnOneFuel(ports, t)) {
                // 一次烧一个燃料，多余的热量留在缓冲里
            }
            double used = Math.min(want, heatBuffer);
            heatBuffer -= used;
            kelvin += used / capacity;
        }
        if (lining != null && kelvin > t.overheat()) {
            double severity = WearState.severity(Math.round(kelvin * 10), Math.round(t.overheat() * 10));
            lining.applyAbnormal(severity, (int) Math.round(seconds * 20));
        }
    }

    private boolean burnOneFuel(PortSet ports, ThermalModel t) {
        for (var e : t.fuels().entrySet()) {
            if (ports.extractItems(s -> s.is(e.getKey()), 1) == 1) {
                heatBuffer += e.getValue();
                return true;
            }
        }
        return false;
    }

    // ---------------- 环境 ----------------

    private Env env(StructureContext ctx) {
        return new Env(thermal != null ? temperature() : Temperature.AMBIENT, ctx.capabilities());
    }

    private record Env(int temperature, CapabilitySet capabilities) implements ProcessEnvironment {
        @Override public long pressure() { return AMBIENT_PRESSURE; }
        @Override public long availablePower() { return 0; } // 能源端口在后续里程碑接入
    }

    // ---------------- 生命周期 ----------------

    @Override
    public void onSuspended(StructureContext ctx, SuspendReason reason) {
        ctx.setActive(false);
    }

    @Override
    public void onDismantled(StructureContext ctx, DropSink drops) {
        // 进行中的批次投料已经扣除，拆除时随设施损失；端口缓冲留在端口方块里
        resetBatch();
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("recipe", progress.recipeId() == null ? "" : progress.recipeId().toString());
        sink.put("batches", batches);
        if (thermal != null) sink.put("temperature", Temperature.toCelsius(temperature()));
        if (lining != null) lining.writeDataPoints(sink);
    }

    /** 进度 0..1（无批次时为 0）。 */
    public double fraction(RecipeManager rm) {
        ProcessRecipe r = currentRecipe(rm);
        return r == null ? 0 : finished ? 1 : progress.fraction(r.duration());
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("progress", progress.save());
        tag.putInt("batches", batches);
        tag.putBoolean("finished", finished);
        tag.putDouble("kelvin", kelvin);
        tag.putDouble("heat_buffer", heatBuffer);
        if (lining != null) {
            CompoundTag l = new CompoundTag();
            lining.save(l);
            tag.put("lining", l);
        }
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        progress.load(tag.getCompound("progress"));
        batches = tag.getInt("batches");
        finished = tag.getBoolean("finished");
        kelvin = tag.contains("kelvin") ? tag.getDouble("kelvin") : ThermalModel.AMBIENT_K;
        heatBuffer = tag.getDouble("heat_buffer");
        if (lining != null && tag.contains("lining")) lining.load(tag.getCompound("lining"));
    }
}
