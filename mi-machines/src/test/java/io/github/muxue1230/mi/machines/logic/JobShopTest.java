package io.github.muxue1230.mi.machines.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JobShopTest {
    /** 配方：车 4 tick → 磨 4 tick。原料无限，出料无限，电够。 */
    static final List<JobShop.Op> SHAFT = List.of(new JobShop.Op("turning", 4), new JobShop.Op("grinding", 4));

    static JobShop.Env<String> env(List<JobShop.Op> ops, int[] started) {
        return new JobShop.Env<>() {
            public String start(String firstOp) {
                if (!ops.getFirst().type().equals(firstOp)) return null;
                started[0]++;
                return "shaft";
            }

            public List<JobShop.Op> ops(String r) {
                return ops;
            }

            public boolean emit(String r) {
                return true;
            }

            public boolean power(int working, int dt) {
                return true;
            }
        };
    }

    static long run(JobShop<String> shop, JobShop.Env<String> env, int ticks) {
        for (int t = 0; t < ticks; t++) shop.tick(env, 1);
        return shop.completed();
    }

    @Test
    void piecesFlowBetweenMachinesAndPipeline() {
        JobShop<String> shop = new JobShop<>();
        shop.resize(Map.of("turning", 1, "grinding", 1));
        long made = run(shop, env(SHAFT, new int[1]), 400);
        // 流水作业：车床和磨床同时干活，稳态每 4 tick 一件（串行做要 8 tick 一件）
        assertTrue(made >= 90, "车、磨应同时加工不同零件，实际 " + made);
    }

    @Test
    void secondMachineOfBottleneckDoublesThroughput() {
        List<JobShop.Op> ops = List.of(new JobShop.Op("milling", 8), new JobShop.Op("grinding", 2));
        JobShop<String> one = new JobShop<>();
        one.resize(Map.of("milling", 1, "grinding", 1));
        JobShop<String> two = new JobShop<>();
        two.resize(Map.of("milling", 2, "grinding", 1));
        long a = run(one, env(ops, new int[1]), 400);
        long b = run(two, env(ops, new int[1]), 400);
        assertTrue(b >= a * 1.8, "瓶颈工序加一台机床产能应接近翻倍：" + a + " → " + b);
    }

    @Test
    void missingNextMachineParksPieceOnRack() {
        JobShop<String> shop = new JobShop<>();
        shop.resize(Map.of("turning", 1));
        int[] started = new int[1];
        run(shop, env(SHAFT, started), 100);
        assertEquals(0, shop.completed());
        assertTrue(shop.rackSize() <= shop.stations(), "料架容量不超过工位数");
        assertEquals(shop.pieces(), started[0], "开出的零件都还在（料架或机床上）");
        // 装上磨床后料架上的零件继续加工
        shop.resize(Map.of("turning", 1, "grinding", 1));
        run(shop, env(SHAFT, started), 100);
        assertTrue(shop.completed() > 0);
    }

    @Test
    void saveAndLoadKeepsProgress() {
        JobShop<String> shop = new JobShop<>();
        shop.resize(Map.of("turning", 1, "grinding", 1));
        run(shop, env(SHAFT, new int[1]), 6);
        var tag = shop.save(r -> r);
        JobShop<String> copy = new JobShop<>();
        copy.resize(Map.of("turning", 1, "grinding", 1));
        copy.load(tag, id -> id);
        assertEquals(shop.pieces(), copy.pieces());
        assertEquals(shop.completed(), copy.completed());
    }
}
