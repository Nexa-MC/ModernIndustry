package io.github.muxue1230.mi.machines.control;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControlProgramTest {
    private static List<ControlProgram.Action> run(String src, Map<String, Double> sensors) {
        List<ControlProgram.Action> done = new ArrayList<>();
        ControlProgram p = ControlProgram.parse(src);
        assertTrue(p.errors().isEmpty(), () -> "errors: " + p.errors());
        p.run(new ControlProgram.Io() {
            @Override public double read(String name) { return sensors.getOrDefault(name, Double.NaN); }
            @Override public boolean act(ControlProgram.Action a) { done.add(a); return true; }
        });
        return done;
    }

    @Test
    void thenAndElse() {
        String src = "IF temp > 300 THEN STOP boiler ELSE START boiler";
        assertEquals(ControlProgram.Verb.STOP, run(src, Map.of("temp", 350.0)).getFirst().verb());
        assertEquals(ControlProgram.Verb.START, run(src, Map.of("temp", 250.0)).getFirst().verb());
    }

    @Test
    void chineseKeywordsAndMultipleActions() {
        var a = run("如果 液位<1000 并且 redstone=0 则 阀门 inlet 100；启动 pump", Map.of("液位", 500.0, "redstone", 0.0));
        assertEquals(2, a.size());
        assertEquals(new ControlProgram.Action(ControlProgram.Verb.VALVE, "inlet", 100), a.get(0));
        assertEquals(new ControlProgram.Action(ControlProgram.Verb.START, "pump", 0), a.get(1));
    }

    @Test
    void orChainsLeftToRight() {
        assertEquals(1, run("IF a > 1 OR b > 1 THEN SIGNAL 15", Map.of("a", 0.0, "b", 2.0)).size());
        assertEquals(0, run("IF a > 1 AND b > 1 THEN SIGNAL 15", Map.of("a", 0.0, "b", 2.0)).size());
    }

    @Test
    void reportsErrorsPerLine() {
        var p = ControlProgram.parse("# 注释\nIF x ~ 3 THEN STOP a\nIF x > 3 STOP a\nIF x > 3 THEN VALVE a 150\nIF x > 3 THEN STOP a");
        assertEquals(3, p.errors().size());
        assertEquals(2, p.errors().get(0).line());
        assertEquals(1, p.rules().size());
        assertEquals(3, p.cost());
    }

    @Test
    void missingSensorSkipsRule() {
        var p = ControlProgram.parse("IF nope > 1 THEN STOP a");
        var missing = p.run(new ControlProgram.Io() {
            @Override public double read(String name) { return Double.NaN; }
            @Override public boolean act(ControlProgram.Action a) { throw new AssertionError(); }
        });
        assertEquals(List.of("nope"), missing);
    }
}
