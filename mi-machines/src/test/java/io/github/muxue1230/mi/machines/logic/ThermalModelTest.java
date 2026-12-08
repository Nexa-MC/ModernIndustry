package io.github.muxue1230.mi.machines.logic;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThermalModelTest {
    private static ThermalModel blastFurnace() {
        CompoundTag t = new CompoundTag();
        t.putDouble("heat_capacity", 50_000);
        t.putDouble("loss", 675);
        t.putDouble("target", 1500);
        t.putDouble("overheat", 1800);
        return ThermalModel.parse(t);
    }

    @Test
    void coolingIsExponentialAndStableForLargeSteps() {
        ThermalModel m = blastFurnace();
        double hot = m.target();
        // 时间常数 C / loss ≈ 74 s：一个时间常数后温差剩 1/e
        double tau = 50_000 / 675.0;
        double after = m.cool(hot, tau, 1);
        assertEquals((hot - ThermalModel.AMBIENT_K) / Math.E, after - ThermalModel.AMBIENT_K, 1e-6);
        // 很长的步长不会越过环境温度
        assertEquals(ThermalModel.AMBIENT_K, m.cool(hot, 1e6, 1), 1e-6);
        // 分段冷却与一次冷却结果相同（dt 累加不丢精度）
        assertEquals(m.cool(hot, 60, 1), m.cool(m.cool(hot, 20, 1), 40, 1), 1e-9);
    }

    @Test
    void recipeHeatBalancesLossesAtOperatingTemperature() {
        ThermalModel m = blastFurnace();
        // 设施规格：每 10 s 一批放热 10 MJ = 1 MW；1500 °C 时散热也约 1 MW
        double lossW = 675 * (m.target() - ThermalModel.AMBIENT_K);
        assertTrue(Math.abs(lossW - 1_000_000) < 20_000, "散热 " + lossW + " W 应与放热 1 MW 大致平衡");
        assertTrue(m.overheat() > m.target());
    }
}
