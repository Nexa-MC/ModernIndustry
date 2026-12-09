package io.github.muxue1230.mi.machines.power;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TorqueTest {
    @Test
    void noLoadKeepsSpeed() {
        assertEquals(120, LineNetworks.loadedRpm(120, 10_000, 0, 1600), 1e-9);
    }

    @Test
    void overTorqueStalls() {
        assertEquals(0, LineNetworks.loadedRpm(120, 10_000, 1700, 1600), 1e-9);
    }

    @Test
    void powerLimitSlowsDown() {
        // 10 kW 带 1000 N·m：ω = 10 rad/s ≈ 95.5 rpm，低于空载 120 rpm
        assertEquals(10 * 30 / Math.PI, LineNetworks.loadedRpm(120, 10_000, 1000, 1600), 1e-6);
        // 轻载时不超过空载转速
        assertEquals(120, LineNetworks.loadedRpm(120, 10_000, 100, 1600), 1e-9);
    }
}
