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
        assertFalse(lining.applyAbnormal(WearState.severity(1500, 1800), 1000), "未越界不产生异常损耗");
        assertEquals(0, lining.damage());
        assertFalse(lining.applyAbnormal(1.0, 60));
        assertTrue(lining.applyAbnormal(2.0, 20)); // 60 + 40 = 100
        assertTrue(lining.isWornOut());
        lining.repair();
        assertEquals(1.0, lining.remaining());
    }

    @Test
    void normalWearCountsUnitsAndStacksWithAbnormal() {
        WearState plate = new WearState("jaw_plate", 10);
        assertFalse(plate.applyNormal(6));
        assertFalse(plate.applyAbnormal(1.5, 2)); // 6 + 3 = 9
        assertTrue(plate.applyNormal(4));
        assertEquals(10, plate.damage());
        assertFalse(plate.applyNormal(1), "磨尽后不再累计");
    }
}
