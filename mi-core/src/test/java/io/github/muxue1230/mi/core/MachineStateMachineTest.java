package io.github.muxue1230.mi.core;

import io.github.muxue1230.mi.api.machine.MachineStatus;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.core.machine.MachineStateMachine;
import io.github.muxue1230.mi.core.machine.WearState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MachineStateMachineTest {
    @Test
    void faultIsStickyUntilCleared() {
        MachineStateMachine m = new MachineStateMachine();
        m.running(1);
        m.fault(ReasonCode.OVERHEAT, 2);
        assertFalse(m.running(3), "故障期间业务逻辑不能把状态改回运行");
        assertEquals(MachineStatus.FAULT, m.status());
        assertTrue(m.clearFault(4));
        assertEquals(MachineStatus.IDLE, m.status());
    }

    @Test
    void offIgnoresLogicUntilTurnedOn() {
        MachineStateMachine m = new MachineStateMachine();
        m.turnOff(ReasonCode.STOPPED_BY_USER, 0);
        assertFalse(m.blocked(ReasonCode.MISSING_INPUT, 1));
        assertFalse(m.fault(ReasonCode.OVERHEAT, 1), "关机设备不会进入故障");
        assertTrue(m.turnOn(2));
        assertTrue(m.blocked(ReasonCode.MISSING_INPUT, 3));
        assertEquals(ReasonCode.MISSING_INPUT, m.reason());
    }

    @Test
    void wearOnlyUnderAbnormalConditions() {
        WearState lining = new WearState("lining", 100);
        assertEquals(1.0, WearState.acceleration(1500, 1800), "未越界不加速");
        assertFalse(lining.applyNormal(60));
        assertTrue(lining.apply(20, 2.0)); // 60 + 20 × 2 = 100
        assertTrue(lining.isWornOut());
        lining.repair();
        assertEquals(1.0, lining.remaining());
    }

    @Test
    void accelerationIsCappedAtTenTimes() {
        WearState plate = new WearState("jaw_plate", 100);
        assertFalse(plate.apply(5, 50.0)); // 封顶 10 倍 → 50
        assertEquals(50, plate.damage());
        assertTrue(plate.apply(5, 10.0));
        assertFalse(plate.applyNormal(1), "磨尽后不再累计");
    }
}
