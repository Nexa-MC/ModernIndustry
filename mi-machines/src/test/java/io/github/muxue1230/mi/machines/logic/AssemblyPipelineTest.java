package io.github.muxue1230.mi.machines.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssemblyPipelineTest {
    /** 无限供料、5 道工序的配方。 */
    static final class Env implements AssemblyPipeline.Env<String> {
        int bases = Integer.MAX_VALUE;
        int emitted;
        boolean power = true;

        @Override public String startPiece() { return bases-- > 0 ? "motor" : null; }
        @Override public int steps(String r) { return 5; }
        @Override public boolean takeParts(String r, int step) { return true; }
        @Override public boolean emit(String r) { emitted++; return true; }
        @Override public boolean power(int working, int dt) { return power; }
    }

    static int run(int stations, int ticks) {
        Env env = new Env();
        AssemblyPipeline<String> p = new AssemblyPipeline<>(stations, 80);
        for (int t = 0; t < ticks; t++) p.tick(env, 1);
        return env.emitted;
    }

    @Test
    void fullLineProducesOnePerStep() {
        // 5 工位：第一件约 5×80 tick，之后每 80 tick 一件（工件移动不占时间之外的额外 tick）
        int a = run(5, 80 * 5 + 10);
        int b = run(5, 80 * 15 + 10);
        assertEquals(1, a);
        assertTrue(b - a >= 9, "满载后应接近每道工序 1 件，实际 " + (b - a));
    }

    @Test
    void shortLineLoopsAtLastStation() {
        // 1 工位：每件 5 道工序都在同一个工位做，每 400 tick 一件
        assertEquals(2, run(1, 80 * 10 + 5));
        // 3 工位：比 1 工位快，比 5 工位慢
        int three = run(3, 80 * 30);
        assertTrue(three > run(1, 80 * 30) && three < run(5, 80 * 30), "3 工位产量应介于两者之间：" + three);
    }

    @Test
    void noPowerNoProgress() {
        Env env = new Env();
        env.power = false;
        AssemblyPipeline<String> p = new AssemblyPipeline<>(5, 80);
        for (int t = 0; t < 1000; t++) p.tick(env, 1);
        assertEquals(0, env.emitted);
        assertEquals(1, p.pieces());
    }
}
