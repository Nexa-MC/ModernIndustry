package io.github.muxue1230.mi.process;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProcessProgressTest {
    @Test
    void progressAccumulatesWithoutLoss() {
        ProcessProgress p = new ProcessProgress();
        p.select(ResourceLocation.parse("mi:test"));
        assertEquals(0, p.advance(150, 1.0, 200));
        assertEquals(1, p.advance(100, 1.0, 200)); // 250 → 1 批，余 50
        assertEquals(50, p.progress(), 1e-9);
        // 欠压 50%：400 tick 只推进 200
        assertEquals(1, p.advance(400, 0.5, 200));
        // 低频调度 / 超预算顺延：dt 很大时一次完成多批
        assertEquals(3, p.advance(600, 1.0, 200));
    }

    @Test
    void switchingRecipeResets() {
        ProcessProgress p = new ProcessProgress();
        p.select(ResourceLocation.parse("mi:a"));
        p.advance(100, 1.0, 200);
        p.select(ResourceLocation.parse("mi:b"));
        assertEquals(0, p.progress(), 1e-9);
    }
}
