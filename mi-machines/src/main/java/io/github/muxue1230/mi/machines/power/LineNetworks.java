package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.core.config.MiServerConfig;
import io.github.muxue1230.mi.energy.ElectricGridSolver;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 一个世界里的线路网络（电网、传动轴网络）。主规格 4.3：
 * <ul>
 *   <li>网络只在线路放置 / 破坏时失效，下次用到时从产出端按需重建，运行时不扫描；</li>
 *   <li>每 10 tick 求解一次：从产出端取能量，按 {@link ElectricGridSolver} 分给取用端，电网扣 I²R 线损；</li>
 *   <li>机械网络视为刚体，共享产出端的最高转速；</li>
 *   <li>取用端电压等级低于网络时（没有保护装置）过压损毁，高于网络时欠压、收不到电。</li>
 * </ul>
 * 网络缓存只放在内存里：重启后由产出端第一次送电时重建。
 */
public final class LineNetworks {
    public static final int SOLVE_INTERVAL = 10;
    private static final int MAX_LINE_BLOCKS = 65_536;
    private static final Map<ServerLevel, LineNetworks> BY_LEVEL = new WeakHashMap<>();

    private final ServerLevel level;
    private final Long2ObjectOpenHashMap<Net> byPos = new Long2ObjectOpenHashMap<>();

    private LineNetworks(ServerLevel level) {
        this.level = level;
    }

    public static synchronized LineNetworks get(ServerLevel level) {
        return BY_LEVEL.computeIfAbsent(level, LineNetworks::new);
    }

    /** 线路 pos 变化：它和邻居所在的网络作废。 */
    public void invalidate(BlockPos pos) {
        drop(byPos.get(pos.asLong()));
        for (Direction d : Direction.values()) drop(byPos.get(pos.relative(d).asLong()));
    }

    private void drop(@Nullable Net net) {
        if (net == null) return;
        for (long p : net.lines) byPos.remove(p);
        net.dead = true;
    }

    /**
     * 产出端 pos 有能量可送：找到它连着的网络，到求解周期就求解一次。
     * 产出端在多方块里、电动机或创造模式能源里，由它们的 tick 调用。
     */
    public void pump(BlockPos endpoint, EnergyMedium medium) {
        for (Direction d : Direction.values()) {
            BlockPos p = endpoint.relative(d);
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof LineBlock line) || !line.medium().equals(medium) || !line.connects(s, d.getOpposite())) continue;
            Net net = byPos.get(p.asLong());
            if (net == null || net.dead) net = build(p, line);
            if (net != null) net.maybeSolve();
        }
    }

    /** 测试与调试：pos 处线路所在的网络（必要时重建）。 */
    public @Nullable Net netAt(BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof LineBlock line)) return null;
        Net net = byPos.get(pos.asLong());
        return net == null || net.dead ? build(pos, line) : net;
    }

    private @Nullable Net build(BlockPos start, LineBlock type) {
        Net net = new Net(type);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(start.asLong());
        net.lines.add(start.asLong());
        BlockPos.MutableBlockPos cur = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long at = queue.dequeueLong();
            cur.set(at);
            BlockState s = level.getBlockState(cur);
            for (Direction d : Direction.values()) {
                if (!((LineBlock) s.getBlock()).connects(s, d)) continue;
                BlockPos n = cur.relative(d);
                if (!level.isLoaded(n)) continue;
                BlockState ns = level.getBlockState(n);
                if (ns.getBlock() instanceof LineBlock other) {
                    if (type.sameLine(other) && other.connects(ns, d.getOpposite()) && net.lines.add(n.asLong())) {
                        if (net.lines.size() > MAX_LINE_BLOCKS) return null;
                        queue.enqueue(n.asLong());
                    }
                } else {
                    net.boundary.add(n.asLong());
                }
            }
        }
        for (long p : net.lines) {
            byPos.put(p, net);
            if (level.getBlockState(BlockPos.of(p)).getBlock() instanceof BreakerBlock) net.breakers.add(p);
        }
        return net;
    }

    /** 一个连通的线路网络。 */
    public final class Net {
        final LineBlock type;
        final LongOpenHashSet lines = new LongOpenHashSet();
        /** 与线路相邻的非线路位置：设备可能在这里。每次求解时现查方块实体，所以设备放置无需失效网络。 */
        final LongOpenHashSet boundary = new LongOpenHashSet();
        boolean dead;
        /** 上次求解的游戏刻；-1 表示还没求解过。 */
        long lastSolve = -1;
        /** 上次求解的结果（调试与数据点）：送出功率 W、线损 W。 */
        long lastPower;
        long lastLoss;
        /** 平滑后的传输功率 W（断路器判定用）。 */
        double avgPower;
        /** 网络里（闭合的）断路器位置。 */
        final it.unimi.dsi.fastutil.longs.LongArrayList breakers = new it.unimi.dsi.fastutil.longs.LongArrayList();
        /** 机械网络上次求解的实际转速。 */
        double lastRpm;

        public double lastRpm() {
            return lastRpm;
        }

        Net(LineBlock type) {
            this.type = type;
        }

        public int size() {
            return lines.size();
        }

        public long lastPower() {
            return lastPower;
        }

        void maybeSolve() {
            long now = level.getGameTime();
            if (lastSolve >= 0 && now - lastSolve < SOLVE_INTERVAL) return;
            long period = lastSolve < 0 ? SOLVE_INTERVAL : Math.min(now - lastSolve, 20 * SOLVE_INTERVAL);
            lastSolve = now;
            solve(period);
        }

        /** 边界位置上的设备端；分面设备（齿轮箱）按贴着本网络线路的那几面取端。 */
        private List<EnergyEndpoint> endpointsAt(BlockPos pos) {
            if (level.getBlockEntity(pos) instanceof EnergyEndpoints.Sided) {
                List<EnergyEndpoint> list = new ArrayList<>(1);
                for (Direction d : Direction.values()) {
                    if (!lines.contains(pos.relative(d).asLong())) continue;
                    EnergyEndpoint e = EnergyEndpoints.find(level, pos, type.medium(), d);
                    if (e != null && !list.contains(e)) list.add(e);
                }
                return list;
            }
            EnergyEndpoint e = EnergyEndpoints.find(level, pos, type.medium());
            return e == null ? List.of() : List.of(e);
        }

        private void solve(long periodTicks) {
            List<EnergyEndpoint> producers = new ArrayList<>();
            List<EnergyEndpoint> consumers = new ArrayList<>();
            VoltageTier tier = type.tier();
            for (long p : boundary) {
                BlockPos pos = BlockPos.of(p);
                if (!level.isLoaded(pos)) continue;
                for (EnergyEndpoint e : endpointsAt(pos)) {
                    if (tier != null && e.tier() != null && e.tier() != tier) {
                        // 低压设备接到高压线上：过压损毁；高压设备接到低压线上：欠压，收不到电
                        if (!e.isProducer() && e.tier().ordinal() < tier.ordinal()) e.overvoltage();
                        continue;
                    }
                    (e.isProducer() ? producers : consumers).add(e);
                }
            }
            if (producers.isEmpty() || consumers.isEmpty()) {
                lastPower = 0;
                return;
            }
            long supply = 0;
            double rpm = 0;
            for (EnergyEndpoint e : producers) {
                supply = io.github.muxue1230.mi.api.unit.FixedMath.add(supply, Math.max(0, e.available()));
                rpm = Math.max(rpm, e.rpm());
            }
            if (tier == null) {
                // 机械网络：刚体共享转速；负载扭矩超过产出端的最大扭矩则堵转，功率不够则降速
                double load = 0, maxTorque = 0, power = 0;
                for (EnergyEndpoint c : consumers) load += c.loadTorque();
                for (EnergyEndpoint e : producers) {
                    maxTorque += e.maxTorque();
                    power += e.ratedPower();
                }
                rpm = loadedRpm(rpm, power, load, maxTorque);
                lastRpm = rpm;
                for (EnergyEndpoint e : producers) {
                    e.onLoad(supply > 0 ? load * e.available() / (double) supply : load / producers.size());
                }
                if (rpm <= 0) {
                    lastPower = 0;
                    return;
                }
            }
            // I²R 线损：按本周期平均功率计算，从可送出的能量里扣
            long loss = 0;
            if (tier != null && supply > 0) {
                long watts = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(supply, 20, periodTicks);
                loss = ElectricGridSolver.lineLoss(watts, tier.ratedVoltage(), lines.size() * type.ohmPerBlock());
                loss = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(loss, periodTicks, 20);
                loss = Math.min(loss, supply);
            }
            List<ElectricGridSolver.Consumer> req = new ArrayList<>(consumers.size());
            for (int i = 0; i < consumers.size(); i++) req.add(new ElectricGridSolver.Consumer(i, 0, consumers.get(i).demand()));
            long deliverable = supply - loss;
            if (tier != null) deliverable = Math.min(deliverable, io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(tier.lineCapacity(), periodTicks, 20)); // 回路容量
            ElectricGridSolver.Result r = ElectricGridSolver.solve(deliverable, req);
            long delivered = 0;
            for (ElectricGridSolver.Allocation a : r.allocations()) {
                if (a.granted() > 0) delivered += consumers.get(a.id()).accept(a.granted(), rpm);
            }
            long toTake = delivered + (delivered > 0 ? io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(loss, delivered, Math.max(1, supply - loss)) : 0);
            for (EnergyEndpoint e : producers) {
                if (toTake <= 0) break;
                toTake -= e.extract(Math.min(toTake, e.available()));
            }
            lastPower = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(delivered, 20, periodTicks);
            lastLoss = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(loss, 20, periodTicks);
            // 断路器：按约 1 秒的平均功率判定（躲开端口缓冲刚接上时的冲击），超过整定值就跳闸
            avgPower += (lastPower - avgPower) * 0.2;
            for (int i = 0; i < breakers.size(); i++) {
                BlockPos bp = BlockPos.of(breakers.getLong(i));
                BlockState bs = level.getBlockState(bp);
                if (bs.getBlock() instanceof BreakerBlock b && !bs.getValue(BreakerBlock.OPEN) && avgPower > b.tripPower(bs)) {
                    b.trip(level, bp);
                    return;
                }
            }
        }
    }

    /**
     * 带载转速：负载扭矩超过产出端最大扭矩 → 0（堵转）；否则受功率限制 ω = min(ω₀, P / T)。
     *
     * @param rpm       空载转速
     * @param power     产出端能提供的功率 W
     * @param load      负载扭矩 N·m
     * @param maxTorque 产出端最大扭矩之和 N·m
     */
    public static double loadedRpm(double rpm, double power, double load, double maxTorque) {
        if (load <= 0) return rpm;
        if (load > maxTorque) return 0;
        double omega = Math.min(EnergyEndpoint.radPerSecond(rpm), power / load);
        return omega * 30 / Math.PI;
    }

    static boolean explosions() {
        return MiServerConfig.overvoltageExplosion;
    }
}
