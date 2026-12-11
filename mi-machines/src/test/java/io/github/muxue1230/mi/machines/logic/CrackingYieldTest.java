package io.github.muxue1230.mi.machines.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CrackingYieldTest {
    static final long[] NAPHTHA = {500, 200, 300};

    @Test
    void recipeYieldAt850() {
        assertArrayEquals(NAPHTHA, CrackingYield.split(NAPHTHA, 850));
    }

    @Test
    void ethylenePeaksAround875() {
        long peak = CrackingYield.split(NAPHTHA, 875)[0];
        for (int c = 780; c <= 1000; c += 5) assertTrue(CrackingYield.split(NAPHTHA, c)[0] <= peak, "乙烯在 " + c + " °C 超过峰值");
        assertTrue(peak > 500);
    }

    @Test
    void lowSeverityFavoursPropyleneHighSeverityFuelGas() {
        long[] low = CrackingYield.split(NAPHTHA, 800);
        long[] high = CrackingYield.split(NAPHTHA, 950);
        assertTrue(low[1] > 200 && low[0] < 400, "浅度裂解：丙烯多、乙烯少");
        assertTrue(high[2] > 400, "过度裂解：燃料气多");
        assertEquals(0, CrackingYield.ethylene(770));
    }

    @Test
    void massIsConserved() {
        for (int c = 780; c <= 1100; c += 10) {
            long[] s = CrackingYield.split(NAPHTHA, c);
            assertEquals(1000, s[0] + s[1] + s[2]);
            assertTrue(s[2] >= 0);
        }
    }
}
