package io.github.muxue1230.mi.machines.env;

import org.junit.jupiter.api.Test;

import static io.github.muxue1230.mi.machines.env.PollutionMath.AIR;
import static io.github.muxue1230.mi.machines.env.PollutionMath.SOIL;
import static io.github.muxue1230.mi.machines.env.PollutionMath.WATER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PollutionMathTest {
    @Test
    void levels() {
        assertEquals(0, PollutionMath.level(0));
        assertEquals(0, PollutionMath.level(999));
        assertEquals(1, PollutionMath.level(1_000));
        assertEquals(2, PollutionMath.level(4_000));
        assertEquals(3, PollutionMath.level(12_000));
        assertEquals(3, PollutionMath.level(PollutionMath.MAX));
    }

    @Test
    void decayIsFastestInAirAndReachesZero() {
        assertEquals(969, PollutionMath.decay(1_000, AIR, 1)); // 1000 × 0.97 − 1
        assertTrue(PollutionMath.decay(1_000, AIR, 10) < PollutionMath.decay(1_000, WATER, 10));
        assertTrue(PollutionMath.decay(1_000, WATER, 10) < PollutionMath.decay(1_000, SOIL, 10));
        assertEquals(0, PollutionMath.decay(10, AIR, 20));
        assertEquals(0, PollutionMath.decay(5_000, SOIL, 5_000));
        assertEquals(500, PollutionMath.decay(500, SOIL, 0));
    }

    @Test
    void offlineSettlementEqualsRoundByRound() {
        int v = 8_000;
        for (int i = 0; i < 30; i++) v = PollutionMath.decay(v, WATER, 1);
        int once = PollutionMath.decay(8_000, WATER, 30);
        assertTrue(Math.abs(v - once) <= 30, "逐轮 " + v + " 与一次结算 " + once + " 只差取整");
    }

    @Test
    void spreadFlowsDownhillAndFollowsWind() {
        assertEquals(0, PollutionMath.spread(100, 200, AIR, 1, false));
        assertEquals(0, PollutionMath.spread(100, 100, AIR, 1, false));
        int calm = PollutionMath.spread(10_000, 0, AIR, 1, false);
        int downwind = PollutionMath.spread(10_000, 0, AIR, 1, true);
        assertEquals(400, calm);
        assertEquals(1_200, downwind);
        assertEquals(30, PollutionMath.spread(10_000, 0, SOIL, 1, false));
        assertEquals(0, PollutionMath.spread(10_000, 0, AIR, 0, true), "扩散倍率 0 时不扩散");
        // 四个邻居都拿到上限也不会让本区块低于邻居
        assertTrue(4 * PollutionMath.spread(100, 0, AIR, 100, true) <= 100);
    }

    @Test
    void addClamps() {
        assertEquals(0, PollutionMath.add(5, -10));
        assertEquals(PollutionMath.MAX, PollutionMath.add(PollutionMath.MAX - 1, 10));
    }
}
