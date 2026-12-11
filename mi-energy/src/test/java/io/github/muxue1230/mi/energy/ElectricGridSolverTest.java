package io.github.muxue1230.mi.energy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElectricGridSolverTest {
    @Test
    void hugeDemandsDoNotWrapNegative() {
        // 两个「要多少给多少」的负载：需求求和越界时饱和，不会回绕成负数而把电全送出去
        var r = ElectricGridSolver.solve(1_000, List.of(
                new ElectricGridSolver.Consumer(1, 0, Long.MAX_VALUE),
                new ElectricGridSolver.Consumer(2, 0, Long.MAX_VALUE)));
        assertEquals(Long.MAX_VALUE, r.demand());
        assertTrue(r.delivered() <= 1_000 && r.delivered() >= 0, "送出 " + r.delivered());
    }

    @Test
    void surplusSatisfiesEveryone() {
        var r = ElectricGridSolver.solve(1_000, List.of(new ElectricGridSolver.Consumer(1, 0, 300), new ElectricGridSolver.Consumer(2, 0, 200)));
        assertEquals(500, r.delivered());
        assertEquals(0.5, r.generatorLoad(), 1e-9);
    }

    @Test
    void shortageFollowsPriorityThenProportion() {
        var r = ElectricGridSolver.solve(600, List.of(
                new ElectricGridSolver.Consumer(1, 10, 400),   // 高优先级：全额
                new ElectricGridSolver.Consumer(2, 0, 300),    // 同级按比例分剩下的 200
                new ElectricGridSolver.Consumer(3, 0, 100)));
        assertEquals(400, r.allocations().get(0).granted());
        assertEquals(150, r.allocations().get(1).granted());
        assertEquals(50, r.allocations().get(2).granted());
        assertEquals(0.5, r.allocations().get(1).satisfaction(), 1e-9, "欠压设备减速而不是停机");
    }

    @Test
    void lineLossFavoursHighVoltage() {
        long lv = ElectricGridSolver.lineLoss(32_000, 400, 0.1);
        long mv = ElectricGridSolver.lineLoss(32_000, 10_000, 0.1);
        assertEquals(640, lv);
        assertEquals(1, mv);
    }

    @Test
    void steamEnthalpyMatchesFacilitySpec() {
        assertEquals(2_000, SteamState.LOW_PRESSURE.enthalpyDropPerMb());
        assertEquals(3_000, SteamState.HIGH_PRESSURE.enthalpyDropPerMb());
    }
}
