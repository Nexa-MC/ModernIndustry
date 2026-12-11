package io.github.muxue1230.mi.energy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/**
 * 电网功率分配（主规格 4.2「负载管理」、4.3）：电网每 10 tick 求解一次，两次求解之间按上次结果匀速推进。
 * <ul>
 *   <li>供给 ≥ 需求：全部满足，发电机按比例降出力。</li>
 *   <li>供给 &lt; 需求：按优先级从高到低分配；同一优先级内按需求比例降功率，设备进入「欠压」减速运行而不是停机。</li>
 *   <li>输电损耗按 I²R 计入，由调用方先从可用供给中扣除。</li>
 * </ul>
 * 纯计算、无世界访问，可以在单元测试中直接验证。
 */
public final class ElectricGridSolver {
    public record Consumer(int id, int priority, long demand) {}

    public record Allocation(int id, long granted, double satisfaction) {}

    public record Result(long supply, long demand, long delivered, double generatorLoad, List<Allocation> allocations) {
        public Result {
            allocations = List.copyOf(allocations);
        }
    }

    private ElectricGridSolver() {}

    /**
     * @param supply    本周期可用总功率 W（已扣除线损）
     * @param consumers 负载；priority 越大越优先
     */
    public static Result solve(long supply, List<Consumer> consumers) {
        long demand = 0;
        for (Consumer c : consumers) demand = io.github.muxue1230.mi.api.unit.FixedMath.add(demand, Math.max(0, c.demand()));
        List<Allocation> out = new ArrayList<>(consumers.size());
        if (demand == 0) {
            for (Consumer c : consumers) out.add(new Allocation(c.id(), 0, 1.0));
            return new Result(supply, 0, 0, 0, out);
        }
        if (supply >= demand) {
            for (Consumer c : consumers) out.add(new Allocation(c.id(), Math.max(0, c.demand()), 1.0));
            return new Result(supply, demand, demand, supply == 0 ? 0 : demand / (double) supply, out);
        }
        TreeMap<Integer, List<Consumer>> byPriority = new TreeMap<>(Comparator.reverseOrder());
        for (Consumer c : consumers) byPriority.computeIfAbsent(c.priority(), k -> new ArrayList<>()).add(c);
        long left = Math.max(0, supply);
        long delivered = 0;
        for (List<Consumer> group : byPriority.values()) {
            long groupDemand = 0;
            for (Consumer c : group) groupDemand = io.github.muxue1230.mi.api.unit.FixedMath.add(groupDemand, Math.max(0, c.demand()));
            if (groupDemand == 0) {
                for (Consumer c : group) out.add(new Allocation(c.id(), 0, 1.0));
                continue;
            }
            if (left >= groupDemand) {
                for (Consumer c : group) out.add(new Allocation(c.id(), c.demand(), 1.0));
                left -= groupDemand;
                delivered = io.github.muxue1230.mi.api.unit.FixedMath.add(delivered, groupDemand);
            } else {
                double ratio = left / (double) groupDemand;
                long given = 0;
                for (Consumer c : group) {
                    // 组需求饱和时比例偏大；逐个夹住，保证总分配不超过剩余量
                    long g = Math.min(left - given, (long) Math.floor(Math.max(0, c.demand()) * ratio));
                    given += g;
                    out.add(new Allocation(c.id(), g, c.demand() == 0 ? 1.0 : g / (double) c.demand()));
                }
                delivered += given;
                left = 0;
            }
        }
        out.sort(Comparator.comparingInt(Allocation::id));
        return new Result(supply, demand, delivered, 1.0, out);
    }

    /** 线路 I²R 损耗：P_loss = (P / U)² × R。 */
    public static long lineLoss(long power, long voltage, double resistanceOhm) {
        if (voltage <= 0) return power;
        double current = power / (double) voltage;
        return Math.round(current * current * resistanceOhm);
    }
}
