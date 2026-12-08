package io.github.muxue1230.mi.logistics;

import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.logistics.fluid.FluidThermal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 主规格 5.2：混合按质量加权、散热逼近环境温度、低于凝固点冻结。 */
class FluidThermalTest {
    static final FluidProperties MOLTEN_IRON = new FluidProperties(Temperature.ofCelsius(1538), 0, 820, 6980, false, true, false);

    @Test
    void mixingIsAmountWeighted() {
        int t = FluidThermal.mixTemperature(1000, Temperature.ofCelsius(100), 3000, Temperature.ofCelsius(20));
        assertEquals(40.0, Temperature.toCelsius(t), 0.05);
    }

    @Test
    void coolingApproachesAmbientAndInsulationHelps() {
        int start = Temperature.ofCelsius(1600);
        int bare = FluidThermal.coolTowardsAmbient(start, Temperature.AMBIENT, 1296, MOLTEN_IRON, 50, 0, 20 * 60);
        int insulated = FluidThermal.coolTowardsAmbient(start, Temperature.AMBIENT, 1296, MOLTEN_IRON, 5, 0, 20 * 60);
        assertTrue(bare < insulated, "保温管散热更少");
        assertTrue(bare > Temperature.AMBIENT);
        assertEquals(FluidThermal.Phase.FROZEN, FluidThermal.phase(bare, MOLTEN_IRON), "一分钟裸管运输后铁水应冻结");
        assertEquals(FluidThermal.Phase.FLOWING, FluidThermal.phase(start, MOLTEN_IRON));
    }

    @Test
    void heaterCanHoldTemperature() {
        int start = Temperature.ofCelsius(1600);
        // 平衡温度 = 环境 + P/k：要维持 1600 °C 需要 k × 1580 的加热功率
        int held = FluidThermal.coolTowardsAmbient(start, Temperature.AMBIENT, 1296, MOLTEN_IRON, 10, 10 * 1580, 20 * 600);
        assertEquals(1600.0, Temperature.toCelsius(held), 0.5);
    }
}
