package io.github.muxue1230.mi.core;

import io.github.muxue1230.mi.api.unit.FixedMath;
import io.github.muxue1230.mi.api.unit.Units;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 路线 #6：定点运算越界时饱和，不回绕成负数。 */
class FixedMathTest {
    @Test
    void addAndSubSaturate() {
        assertEquals(Long.MAX_VALUE, FixedMath.add(Long.MAX_VALUE, 1));
        assertEquals(Long.MIN_VALUE, FixedMath.add(Long.MIN_VALUE, -1));
        assertEquals(5, FixedMath.add(2, 3));
        assertEquals(Long.MIN_VALUE, FixedMath.sub(Long.MIN_VALUE, 1));
        assertEquals(Long.MAX_VALUE, FixedMath.sub(Long.MAX_VALUE, -1));
    }

    @Test
    void mulSaturatesBySign() {
        assertEquals(Long.MAX_VALUE, FixedMath.mul(Long.MAX_VALUE / 2, 3));
        assertEquals(Long.MIN_VALUE, FixedMath.mul(Long.MAX_VALUE / 2, -3));
        assertEquals(-6, FixedMath.mul(2, -3));
    }

    @Test
    void mulDivKeepsExactIntermediate() {
        // 10 GJ × 10 GJ 的中间积超过 long，结果仍精确
        long a = 10_000_000_000L;
        assertEquals(a, FixedMath.mulDiv(a, a, a));
        assertEquals(Long.MAX_VALUE, FixedMath.mulDiv(Long.MAX_VALUE, 4, 2));
        assertEquals(Long.MAX_VALUE, FixedMath.mulDiv(Long.MIN_VALUE, 1, -1));
        assertThrows(ArithmeticException.class, () -> FixedMath.mulDiv(1, 1, 0));
    }

    @Test
    void energyForNeverWraps() {
        assertEquals(Long.MAX_VALUE, Units.energyFor(Long.MAX_VALUE, 1200));
        assertEquals(50, Units.energyFor(1000, 1));
    }

    @Test
    void toIntSaturates() {
        assertEquals(Integer.MAX_VALUE, FixedMath.toInt(1L << 40));
        assertEquals(Integer.MIN_VALUE, FixedMath.toInt(-(1L << 40)));
    }
}
