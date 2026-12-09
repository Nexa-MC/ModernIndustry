package io.github.muxue1230.mi.machines.line;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LineRuleTest {
    private static final ResourceLocation STEEL = ResourceLocation.fromNamespaceAndPath("mi", "steel");

    private static LineStationLogic.Product rule(int flat, int groove, int pierce, boolean coiler) {
        return LineStationLogic.rule(new LineStationLogic.Workpiece(STEEL, flat, groove, pierce), coiler);
    }

    @Test
    void productTable() {
        assertEquals(new LineStationLogic.Product("ingot", 1), rule(0, 0, 0, false));
        assertEquals(new LineStationLogic.Product("plate", 1), rule(1, 0, 0, false));
        assertEquals(new LineStationLogic.Product("plate", 2), rule(2, 0, 0, false));
        assertEquals(new LineStationLogic.Product("rod", 2), rule(0, 3, 0, false));
        assertEquals(new LineStationLogic.Product("wire", 4), rule(0, 4, 0, true));
        assertEquals(new LineStationLogic.Product("pipe", 1), rule(0, 0, 2, false));
    }

    @Test
    void wrongCombinationsBecomeScrap() {
        assertEquals("scrap", rule(0, 4, 0, false).form(), "线材要卷取机");
        assertEquals("scrap", rule(1, 1, 0, false).form());
        assertEquals("scrap", rule(3, 0, 0, false).form());
    }

    @Test
    void passesCount() {
        var w = new LineStationLogic.Workpiece(STEEL, 0, 0, 0).pass("groove").pass("groove").pass("flat");
        assertEquals(1, w.flat());
        assertEquals(2, w.groove());
    }
}
