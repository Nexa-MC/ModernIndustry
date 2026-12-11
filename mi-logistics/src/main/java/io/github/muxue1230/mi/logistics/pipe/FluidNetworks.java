package io.github.muxue1230.mi.logistics.pipe;

import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.api.port.FluidEndpoint;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.logistics.fluid.FluidThermal;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.port.PortBlockEntity;
import io.github.muxue1230.mi.platform.MiPlatform;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 一个世界里的管道网络（主规格 4.3、5.2）：
 * <ul>
 *   <li>网络只在管道放置 / 破坏时失效并重建，运行时不扫描方块；</li>
 *   <li>集总模型：整张网络是一个节点，每 5 tick 求解一次，从源头（出料口、水泵）取流体按顺序分给接收端；</li>
 *   <li>压差流量：驱动压力 = 源头流体压力 + 扬程（默认 1 bar），每个接收端的流量上限
 *       = 额定流量 × √(压差 / 1 bar)（最多 4 倍），额定流量取网络里最低一级管道；压差不为正的接收端收不到（不倒流）。
 *       送达的压力 = 驱动压力 − 管阻（满额定流量时 1 bar，按流量平方），不高于源头流体压力、不低于接收端背压；</li>
 *   <li>流体带温度：超出某格管道耐温上限时该格烧穿；液体经过管道按散热系数降温，低于凝固点则冻结堵管；</li>
 *   <li>只有「活跃」网络参与求解：管道刚建好、出料口或水泵往里推时激活，源头都空了就休眠。</li>
 * </ul>
 * 网络缓存只放在内存里：重启后由出料口第一次推送时重建。
 */
public final class FluidNetworks {
    public static final int SOLVE_INTERVAL = 5;
    /** 每格管道的容积 mB（只用于估算流体在管道里停留的时间）。 */
    static final long VOLUME_PER_BLOCK = 250;
    /** 蒸汽冷凝放出的热 J/mB（与低压蒸汽 1 mB = 2 kJ 的可用焓降一致）。 */
    static final double LATENT_J_PER_MB = 2000;
    /** 额定流量对应的压差 Pa。 */
    static final long REFERENCE_DP = 100_000;
    /** 腐蚀性流体每流过这么多 mB，网里每格不耐腐蚀的管道腐蚀一级。 */
    public static final long CORRODE_MB = 8_000;
    /** 压差流量的上限倍数（√16）。 */
    static final double MAX_FLOW_FACTOR = 4.0;
    private static final int MAX_PIPES = 65_536;
    private static final Map<ServerLevel, FluidNetworks> BY_LEVEL = new WeakHashMap<>();

    private final ServerLevel level;
    private final Long2ObjectOpenHashMap<Net> byPos = new Long2ObjectOpenHashMap<>();
    private final Set<Net> active = new LinkedHashSet<>();
    /** 失效后待重建的管道位置：下一次求解时重建并激活。 */
    private final LongOpenHashSet pending = new LongOpenHashSet();

    private FluidNetworks(ServerLevel level) {
        this.level = level;
    }

    public static synchronized FluidNetworks get(ServerLevel level) {
        return BY_LEVEL.computeIfAbsent(level, FluidNetworks::new);
    }

    public static void tickEnd(ServerLevel level) {
        FluidNetworks n;
        synchronized (FluidNetworks.class) {
            n = BY_LEVEL.get(level);
        }
        if (n != null) n.tick();
    }

    /** 管道 pos 变化：它和邻居所在的网络作废；被拆开的每一段都至少含一个邻居，所以从邻居重建即可。 */
    public void invalidate(BlockPos pos) {
        drop(byPos.get(pos.asLong()));
        pending.add(pos.asLong());
        for (Direction d : Direction.values()) {
            drop(byPos.get(pos.relative(d).asLong()));
            pending.add(pos.relative(d).asLong());
        }
    }

    private void drop(@Nullable Net net) {
        if (net == null) return;
        for (long p : net.pipes) byPos.remove(p);
        net.dead = true;
        active.remove(net);
    }

    /** 出料口、水泵往 pipePos 的管道里推：激活它所在的网络。 */
    public void activate(BlockPos pipePos) {
        Net net = netAt(pipePos);
        if (net != null) active.add(net);
    }

    /** 测试与调试：pos 处管道所在的网络（必要时重建）。 */
    public @Nullable Net netAt(BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof PipeBlock)) return null;
        Net net = byPos.get(pos.asLong());
        return net == null || net.dead ? build(pos) : net;
    }

    private void tick() {
        if (level.getGameTime() % SOLVE_INTERVAL != 0) return;
        if (!pending.isEmpty()) {
            long[] ps = pending.toLongArray();
            pending.clear();
            for (long p : ps) {
                BlockPos pos = BlockPos.of(p);
                if (level.isLoaded(pos)) activate(pos);
            }
        }
        for (Net net : new ArrayList<>(active)) {
            if (net.dead || !net.solve()) active.remove(net);
        }
    }

    private @Nullable Net build(BlockPos start) {
        Net net = new Net();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(start.asLong());
        net.pipes.add(start.asLong());
        BlockPos.MutableBlockPos cur = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long at = queue.dequeueLong();
            cur.set(at);
            BlockState pipeState = level.getBlockState(cur);
            PipeBlock pipe = (PipeBlock) pipeState.getBlock();
            if (pipeState.hasBlockEntity()) net.heaters.add(at);
            net.rate = Math.min(net.rate, pipe.mbPerSecond());
            net.lossK += pipe.lossPerBlock();
            for (Direction d : Direction.values()) {
                BlockPos n = cur.relative(d);
                if (!level.isLoaded(n)) continue;
                if (level.getBlockState(n).getBlock() instanceof PipeBlock) {
                    if (net.pipes.add(n.asLong())) {
                        if (net.pipes.size() > MAX_PIPES) return null;
                        queue.enqueue(n.asLong());
                    }
                } else {
                    net.boundary.add(n.asLong());
                }
            }
        }
        for (long p : net.pipes) byPos.put(p, net);
        return net;
    }

    /** 一个连通的管道网络。 */
    public final class Net {
        final LongOpenHashSet pipes = new LongOpenHashSet();
        /** 与管道相邻的非管道位置：设备可能在这里，每次求解现查方块实体。 */
        final LongOpenHashSet boundary = new LongOpenHashSet();
        /** 带方块实体的管道（电伴热）。 */
        final LongOpenHashSet heaters = new LongOpenHashSet();
        long rate = Long.MAX_VALUE;
        double lossK;
        boolean dead;
        long lastSolve = -1;
        long lastFlow;
        long lastDrivePressure;
        long lastDeliveredPressure;
        boolean frozen;
        int rotate;
        double condenseCarry;
        double corrodeCarry;
        double lastHeaterWatts;
        long totalCondensed;

        /** 累计冷凝的蒸汽 mB（测试与调试）。 */
        public long totalCondensed() {
            return totalCondensed;
        }

        public int size() {
            return pipes.size();
        }

        /** 上次求解的流量 mB/s。 */
        public long lastFlow() {
            return lastFlow;
        }

        /** 上次求解的驱动压力 Pa（源头流体压力 + 扬程）。 */
        public long lastDrivePressure() {
            return lastDrivePressure;
        }

        /** 上次求解送达流体的压力 Pa。 */
        public long lastDeliveredPressure() {
            return lastDeliveredPressure;
        }

        /** 流量系数：额定流量的几倍。压差不为正时为 0。 */
        static double flowFactor(long dp) {
            if (dp <= 0) return 0;
            return Math.min(MAX_FLOW_FACTOR, Math.sqrt(dp / (double) REFERENCE_DP));
        }

        /** 上次求解电伴热补给的热功率 W。 */
        public double lastHeaterWatts() {
            return lastHeaterWatts;
        }

        /** 管道里的流体低于凝固点、冻结堵塞。 */
        public boolean frozen() {
            return frozen;
        }

        /** @return 是否保持活跃（还有源头有流体） */
        boolean solve() {
            long now = level.getGameTime();
            long period = lastSolve < 0 ? SOLVE_INTERVAL : Math.max(1, Math.min(now - lastSolve, 20));
            lastSolve = now;

            List<FluidEndpoint> endpoints = new ArrayList<>();
            List<BlockPos> externals = new ArrayList<>();
            List<Direction> externalSides = new ArrayList<>();
            for (long p : boundary) {
                BlockPos pos = BlockPos.of(p);
                if (!level.isLoaded(pos)) continue;
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof FluidEndpoint.Sided sided) {
                    for (Direction d : Direction.values()) {
                        if (!pipes.contains(pos.relative(d).asLong())) continue;
                        FluidEndpoint e = sided.endpoint(d);
                        if (e != null && !endpoints.contains(e)) endpoints.add(e);
                    }
                } else if (be instanceof FluidEndpoint e) {
                    endpoints.add(e);
                } else if (be != null && !(be instanceof PortBlockEntity)) {
                    for (Direction d : Direction.values()) {
                        if (pipes.contains(pos.relative(d).asLong())) {
                            externals.add(pos);
                            externalSides.add(d);
                            break;
                        }
                    }
                }
            }

            Fluid fluid = null;
            TemperedFluid mixed = TemperedFluid.EMPTY;
            List<FluidEndpoint> sources = new ArrayList<>();
            long head = 0;
            for (FluidEndpoint e : endpoints) {
                TemperedFluid o = e.offer();
                if (o.isEmpty()) continue;
                if (fluid == null) fluid = o.fluid();
                if (o.fluid() != fluid) continue;
                mixed = mixed.mix(o);
                sources.add(e);
                head = Math.max(head, Math.max(0, e.pumpHead()));
            }
            if (fluid == null) {
                lastFlow = 0;
                return false;
            }

            long available = mixed.amount();
            int temperature = mixed.temperature();
            if (burn(temperature, mixed.pressure())) {
                lastFlow = 0;
                return false;
            }

            // 压差流量：每个接收端按自己的背压算流量上限；源头自己不当接收端
            long fluidPressure = Math.max(io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA, mixed.pressure());
            long drive = io.github.muxue1230.mi.api.unit.FixedMath.add(fluidPressure, head);
            lastDrivePressure = drive;
            long nominal = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(rate, period, 20);
            int n = endpoints.size() + externals.size();
            long[] cap = new long[n];
            long maxCap = 0;
            for (int i = 0; i < n; i++) {
                long back = i < endpoints.size() ? endpoints.get(i).backPressure() : io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA;
                cap[i] = i < endpoints.size() && sources.contains(endpoints.get(i)) ? 0 : (long) (nominal * flowFactor(drive - back));
                maxCap = Math.max(maxCap, cap[i]);
            }
            long budget = Math.min(available, maxCap);
            FluidProperties props = FluidPropertiesManager.INSTANCE.get(fluid);
            double heater = heaterWatts((int) period);
            lastHeaterWatts = heater;
            int arrive = temperature;
            if (!props.gaseous()) {
                // 液体在管道里停留的时间 ≈ 容积 / 流量，按散热系数降温；电伴热只补偿散热，不把流体加热到比源头更高
                int residence = (int) Math.min(200, pipes.size() * VOLUME_PER_BLOCK * period / Math.max(1, budget));
                arrive = FluidThermal.coolTowardsAmbient(temperature, Temperature.AMBIENT,
                        pipes.size() * VOLUME_PER_BLOCK, props, lossK, heater, residence);
                arrive = Math.min(arrive, Math.max(temperature, Temperature.AMBIENT));
                if (FluidThermal.phase(arrive, props) == FluidThermal.Phase.FROZEN) {
                    frozen = true;
                    lastFlow = 0;
                    return true;
                }
            }
            frozen = false;
            TemperedFluid sample = mixed.withTemperature(arrive);
            // 蒸汽沿途散热：散掉的热按汽化潜热折成冷凝水（凝结在管里，从流量里扣除，能接收水的设备收走，否则排掉）
            if (props.gaseous()) {
                condenseCarry += Math.max(0, lossK * (temperature - Temperature.AMBIENT) / 10.0 - heater) * period / 20.0 / LATENT_J_PER_MB;
            }

            // 先模拟分配，再从源头取出实际要送的量
            long[] plan = new long[n];
            long remaining = budget;
            int start = n == 0 ? 0 : Math.floorMod(rotate++, n);
            for (int k = 0; k < n && remaining > 0; k++) {
                int i = (start + k) % n;
                long want = Math.min(remaining, cap[i]);
                if (want <= 0) continue;
                long got = i < endpoints.size()
                        ? endpoints.get(i).receive(sample.withAmount(want), true)
                        : MiPlatform.get().transfer().insertFluid(level, externals.get(i - endpoints.size()),
                        externalSides.get(i - endpoints.size()), fluid, want, arrive, true);
                plan[i] = got;
                remaining -= got;
            }
            long total = budget - remaining;
            if (total <= 0) {
                lastFlow = 0;
                return true;
            }
            // 送达压力：驱动压力减管阻（按流量平方），不高于源头流体压力（扬程不加压）
            double frac = nominal <= 0 ? 0 : total / (double) nominal;
            long delivered = Math.min(fluidPressure, drive - (long) (REFERENCE_DP * frac * frac));
            lastDeliveredPressure = Math.max(io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA, delivered);
            long taken = 0;
            for (FluidEndpoint s : sources) {
                if (taken >= total) break;
                taken += s.take(total - taken).amount();
            }
            long condensed = Math.min(taken, (long) condenseCarry);
            condenseCarry -= condensed;
            totalCondensed += condensed;
            long left = taken - condensed;
            for (int i = 0; i < n && left > 0; i++) {
                if (plan[i] <= 0) continue;
                long amount = Math.min(plan[i], left);
                left -= i < endpoints.size()
                        ? endpoints.get(i).receive(sample.withAmount(amount)
                                .withPressure(Math.max(endpoints.get(i).backPressure(), lastDeliveredPressure)), false)
                        : MiPlatform.get().transfer().insertFluid(level, externals.get(i - endpoints.size()),
                        externalSides.get(i - endpoints.size()), fluid, amount, arrive, false);
            }
            if (condensed > 0) {
                TemperedFluid water = new TemperedFluid(net.minecraft.world.level.material.Fluids.WATER, condensed, Temperature.ofCelsius(100));
                long cw = condensed;
                for (FluidEndpoint e : endpoints) {
                    if (cw <= 0) break;
                    cw -= e.receive(water.withAmount(cw), false);
                }
            }
            lastFlow = (taken - condensed - left) * 20 / period;
            if (props.corrosive()) {
                corrodeCarry += (taken - left) / (double) CORRODE_MB;
                while (corrodeCarry >= 1 && !dead) {
                    corrodeCarry -= 1;
                    corrode();
                }
            }
            return true;
        }

        /** 电伴热：网里每格带 PipeHeater 的管道补给的热功率之和。 */
        private double heaterWatts(int ticks) {
            double w = 0;
            for (long p : heaters) {
                BlockPos pos = BlockPos.of(p);
                if (level.getBlockEntity(pos) instanceof PipeHeater h) w += h.drawHeat(ticks);
            }
            return w;
        }

        /** 不耐腐蚀的管道各腐蚀一级；已到第 3 级的泄漏损毁。 */
        private void corrode() {
            List<BlockPos> leak = new ArrayList<>();
            for (long p : pipes) {
                BlockPos pos = BlockPos.of(p);
                BlockState s = level.getBlockState(pos);
                if (!(s.getBlock() instanceof PipeBlock pipe) || pipe.corrosionResistant()) continue;
                int c = s.getValue(PipeBlock.CORROSION);
                if (c >= 3) leak.add(pos);
                else level.setBlock(pos, s.setValue(PipeBlock.CORROSION, c + 1), 2);
            }
            for (BlockPos pos : leak) level.destroyBlock(pos, false);
        }

        /** 流体温度或压力超出某格管道的上限：那几格烧穿 / 爆管。@return 是否有管道损毁 */
        private boolean burn(int temperature, long pressure) {
            List<BlockPos> weak = new ArrayList<>();
            for (long p : pipes) {
                BlockPos pos = BlockPos.of(p);
                if (level.getBlockState(pos).getBlock() instanceof PipeBlock pipe
                        && (pipe.maxTemperature() < temperature || pipe.maxPressure() < pressure)) weak.add(pos);
            }
            for (BlockPos pos : weak) level.destroyBlock(pos, false);
            return !weak.isEmpty();
        }
    }
}
