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
        assertTrue(m.turnOn(2));
        assertTrue(m.blocked(ReasonCode.MISSING_INPUT, 3));
        assertEquals(ReasonCode.MISSING_INPUT, m.reason());
    }

    @Test
    void faultSurvivesPowerCycle() {
        MachineStateMachine m = new MachineStateMachine();
        m.fault(ReasonCode.WORN_OUT, 1);
        m.turnOff(ReasonCode.STOPPED_BY_USER, 2);
        assertEquals(MachineStatus.OFF, m.status());
        assertEquals(ReasonCode.WORN_OUT, m.latchedFault(), "关机应锁存故障原因");
        assertTrue(m.turnOn(3));
        assertEquals(MachineStatus.FAULT, m.status(), "重新开机应回到故障，不能靠关机绕过维修");
        assertEquals(ReasonCode.WORN_OUT, m.reason());
        // 关机期间发生的故障同样锁存；关机中维修只清锁存，保持关机
        m.clearFault(4);
        m.turnOff(ReasonCode.STOPPED_BY_USER, 5);
        assertTrue(m.fault(ReasonCode.OVERHEAT, 6));
        assertEquals(MachineStatus.OFF, m.status());
        var saved = m.save();
        MachineStateMachine loaded = new MachineStateMachine();
        loaded.load(saved);
        assertEquals(ReasonCode.OVERHEAT, loaded.latchedFault(), "锁存的故障应随存档保存");
        assertTrue(loaded.clearFault(7));
        assertEquals(MachineStatus.OFF, loaded.status());
        assertTrue(loaded.turnOn(8));
        assertEquals(MachineStatus.IDLE, loaded.status());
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
