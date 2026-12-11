package io.github.muxue1230.mi.core.api;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.capability.MergeRule;
import io.github.muxue1230.mi.api.capability.StructureCapability;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 路线 #2：能力与指令注册冲突必须立刻报错，不能静默采用先到的一方。 */
class RegistrationConflictTest {
    @Test
    void sameCapabilitySameRuleIsIdempotent() {
        var a = StructureCapability.register(MiConstants.id("test/idem"), MergeRule.SUM);
        assertSame(a, StructureCapability.register(MiConstants.id("test/idem"), MergeRule.SUM));
    }

    @Test
    void conflictingRuleThrows() {
        StructureCapability.register(MiConstants.id("test/conflict"), MergeRule.SUM);
        assertThrows(IllegalStateException.class, () -> StructureCapability.register(MiConstants.id("test/conflict"), MergeRule.MIN));
    }

    @Test
    void implicitFromDataThenCodeWithOtherRuleThrows() {
        var implicit = StructureCapability.byId(MiConstants.id("test/data_first"));
        assertEquals(MergeRule.MAX, implicit.rule());
        assertTrue(StructureCapability.implicitIds().contains(MiConstants.id("test/data_first")));
        assertThrows(IllegalStateException.class, () -> StructureCapability.register(MiConstants.id("test/data_first"), MergeRule.SUM));
    }

    @Test
    void implicitThenMatchingRegistrationClearsImplicit() {
        StructureCapability.byId(MiConstants.id("test/data_then_code"));
        StructureCapability.register(MiConstants.id("test/data_then_code"), MergeRule.MAX);
        assertFalse(StructureCapability.implicitIds().contains(MiConstants.id("test/data_then_code")));
    }

    @Test
    void prefixesInferRules() {
        assertEquals(MergeRule.ANY, StructureCapability.byId(MiConstants.id("catalyst/test_x")).rule());
        assertEquals(MergeRule.SUM, StructureCapability.byId(MiConstants.id("operation/test_y")).rule());
        assertSame(StructureCapability.byId(MiConstants.id("operation/test_y")), StructureCapability.operation(MiConstants.id("test_y")));
    }
}
