package io.github.muxue1230.mi.logistics.pipe;

import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.logistics.fluid.FluidThermal;
import io.github.muxue1230.mi.logistics.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.port.PortBlockEntity;
import io.github.muxue1230.mi.platform.MiPlatform;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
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
 *   <li>集总模型：整张网络是一个节点，每 5 tick 求解一次，从源头（出料口、水泵）取流体按顺序分给接收端，
 *       流量上限取网络里最低一级管道；</li>
 *   <li>流体带温度：超出某格管道耐温上限时该格烧穿；液体经过管道按散热系数降温，低于凝固点则冻结堵管；</li>
 *   <li>只有「活跃」网络参与求解：管道刚建好、出料口或水泵往里推时激活，源头都空了就休眠。</li>
 * </ul>
 * 网络缓存只放在内存里：重启后由出料口第一次推送时重建。
 */
public final class FluidNetworks {
    public static final int SOLVE_INTERVAL = 5;
    /** 每格管道的容积 mB（只用于估算流体在管道里停留的时间）。 */
    static final long VOLUME_PER_BLOCK = 250;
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
            PipeBlock pipe = (PipeBlock) level.getBlockState(cur).getBlock();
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
        long rate = Long.MAX_VALUE;
        double lossK;
        boolean dead;
        long lastSolve = -1;
        long lastFlow;
        boolean frozen;
        int rotate;

        public int size() {
            return pipes.size();
        }

        /** 上次求解的流量 mB/s。 */
        public long lastFlow() {
            return lastFlow;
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
                if (be instanceof FluidEndpoint e) {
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
            long available = 0;
            int temperature = Temperature.AMBIENT;
            List<FluidEndpoint> sources = new ArrayList<>();
            for (FluidEndpoint e : endpoints) {
                TemperedFluid o = e.offer();
                if (o.isEmpty()) continue;
                if (fluid == null) fluid = o.fluid();
                if (o.fluid() != fluid) continue;
                temperature = available == 0 ? o.temperature()
                        : FluidThermal.mixTemperature(available, temperature, o.amount(), o.temperature());
                available += o.amount();
                sources.add(e);
            }
            if (fluid == null) {
                lastFlow = 0;
                return false;
            }

            if (burn(temperature)) {
                lastFlow = 0;
                return false;
            }

            long budget = Math.min(available, rate * period / 20);
            FluidProperties props = FluidPropertiesManager.INSTANCE.get(fluid);
            int arrive = temperature;
            if (!props.gaseous()) {
                // 液体在管道里停留的时间 ≈ 容积 / 流量，按散热系数降温
                int residence = (int) Math.min(200, pipes.size() * VOLUME_PER_BLOCK * period / Math.max(1, budget));
                arrive = FluidThermal.coolTowardsAmbient(temperature, Temperature.AMBIENT,
                        pipes.size() * VOLUME_PER_BLOCK, props, lossK, 0, residence);
                if (FluidThermal.phase(arrive, props) == FluidThermal.Phase.FROZEN) {
                    frozen = true;
                    lastFlow = 0;
                    return true;
                }
            }
            frozen = false;

            // 先模拟分配，再从源头取出实际要送的量
            int n = endpoints.size() + externals.size();
            long[] plan = new long[n];
            long remaining = budget;
            int start = n == 0 ? 0 : Math.floorMod(rotate++, n);
            for (int k = 0; k < n && remaining > 0; k++) {
                int i = (start + k) % n;
                long got = i < endpoints.size()
                        ? endpoints.get(i).receive(new TemperedFluid(fluid, remaining, arrive), true)
                        : MiPlatform.get().transfer().insertFluid(level, externals.get(i - endpoints.size()),
                        externalSides.get(i - endpoints.size()), fluid, remaining, arrive, true);
                plan[i] = got;
                remaining -= got;
            }
            long total = budget - remaining;
            if (total <= 0) {
                lastFlow = 0;
                return true;
            }
            long taken = 0;
            for (FluidEndpoint s : sources) {
                if (taken >= total) break;
                taken += s.take(total - taken).amount();
            }
            long left = taken;
            for (int i = 0; i < n && left > 0; i++) {
                if (plan[i] <= 0) continue;
                long amount = Math.min(plan[i], left);
                left -= i < endpoints.size()
                        ? endpoints.get(i).receive(new TemperedFluid(fluid, amount, arrive), false)
                        : MiPlatform.get().transfer().insertFluid(level, externals.get(i - endpoints.size()),
                        externalSides.get(i - endpoints.size()), fluid, amount, arrive, false);
            }
            lastFlow = (taken - left) * 20 / period;
            return true;
        }

        /** 流体温度超出某格管道的耐温上限：那几格烧穿。@return 是否有管道烧穿 */
        private boolean burn(int temperature) {
            List<BlockPos> weak = new ArrayList<>();
            for (long p : pipes) {
                BlockPos pos = BlockPos.of(p);
                if (level.getBlockState(pos).getBlock() instanceof PipeBlock pipe && pipe.maxTemperature() < temperature) weak.add(pos);
            }
            for (BlockPos pos : weak) level.destroyBlock(pos, false);
            return !weak.isEmpty();
        }
    }
}
