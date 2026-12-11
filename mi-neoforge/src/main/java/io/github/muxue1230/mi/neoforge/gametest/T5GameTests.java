package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.logic.BatteryBankLogic;
import io.github.muxue1230.mi.machines.logic.GasTurbineLogic;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.F;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.fluidIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.fluidOut;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.form;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemOut;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.power;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.reason;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.at;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.place;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 阶段 4c（T5）的游戏内测试：燃气轮机、余热锅炉、精密铸造、液流电池站、超高压变电站。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class T5GameTests {
    private T5GameTests() {}

    /** 燃气轮机（1 级）：烧天然气发电，排气从出料口送出；功率接近 800 kW × 35%。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void gasTurbineBurnsGasAndExhausts(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        ControllerBlockEntity be = build(h, "gas_turbine", ctrl, F, new int[]{1});
        FluidPortBlockEntity fuel = fluidIn(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity exhaust = fluidOut(h, ctrl, 1, 0, 0);
        EnergyPortBlockEntity out = place(h, at(h, ctrl, F, -1, 0, 4), MiPower.MV_ENERGY_OUTPUT_PORT.get(), EnergyPortBlockEntity.class);
        form(h, be, "燃气轮机");
        fuel.tank().fill(new TemperedFluid(MiFluids.NATURAL_GAS.get(), 4000, Temperature.ofCelsius(25)), false);
        GasTurbineLogic logic = (GasTurbineLogic) be.logic();
        h.onEachTick(() -> out.draw(Long.MAX_VALUE));
        h.succeedWhen(() -> {
            check(h, logic.power() > 250_000 && logic.power() < 300_000, "满负荷应约 280 kW，实际 " + logic.power() + "，状态 " + reason(be));
            check(h, !exhaust.tank().isEmpty() && exhaust.tank().fluid() == MiFluids.HOT_EXHAUST.get()
                    && exhaust.tank().temperature() >= Temperature.ofCelsius(540), "排气应是 550 °C 高温烟气");
        });
    }

    /** 余热锅炉：1000 mB 高温排气 + 120 mB 水 → 120 mB 40 bar 高压蒸汽。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void heatRecoveryBoilerRaisesSteam(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "heat_recovery_boiler", ctrl, F, new int[0]);
        FluidPortBlockEntity ex = fluidIn(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity water = fluidIn(h, ctrl, 1, 0, 0);
        FluidPortBlockEntity steam = fluidOut(h, ctrl, 0, 0, 2);
        form(h, be, "余热锅炉");
        ex.tank().fill(new TemperedFluid(MiFluids.HOT_EXHAUST.get(), 1000, Temperature.ofCelsius(550)), false);
        water.tank().fill(new TemperedFluid(Fluids.WATER, 120, Temperature.ofCelsius(25)), false);
        h.succeedWhen(() -> check(h, steam.tank().fluid() == MiFluids.HIGH_PRESSURE_STEAM.get() && steam.tank().amount() == 120
                        && steam.tank().content().pressure() >= Units.bar(39),
                "应得 120 mB 高压蒸汽，实际 " + steam.tank().amount() + "，状态 " + reason(be)));
    }

    /** 精密铸造炉：高温合金熔体浇陶瓷型壳，出 2 片透平叶片。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void precisionCastingMakesBlades(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "precision_casting", ctrl, F, new int[0]);
        ItemPortBlockEntity in = itemIn(h, ctrl, -1, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, 1, 0, 0);
        FluidPortBlockEntity melt = fluidIn(h, ctrl, 0, 0, 2);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), 0, 1, 2, 0, 1, 3);
        form(h, be, "精密铸造炉");
        in.setItem(0, new ItemStack(MiItems.CERAMIC_SHELL.get(), 1));
        melt.tank().fill(new TemperedFluid(MvpGameTests.molten("superalloy"), 288, Temperature.ofCelsius(1450)), false);
        h.succeedWhen(() -> check(h, out.count(s -> s.is(MiItems.SUPERALLOY_TURBINE_BLADE.get())) == 2,
                "应铸出 2 片高温合金叶片，状态 " + reason(be)));
    }

    /** 液流电池站：灌 1000 mB 钒电解液 = 50 MJ 容量，进线有电就充。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void flowBatteryCapacityFollowsElectrolyte(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        ControllerBlockEntity be = build(h, "flow_battery", ctrl, F, new int[]{1});
        place(h, at(h, ctrl, F, -2, 0, 0), MiPower.MV_ENERGY_PORT.get(), EnergyPortBlockEntity.class);
        place(h, at(h, ctrl, F, 2, 0, 0), MiPower.MV_ENERGY_OUTPUT_PORT.get(), EnergyPortBlockEntity.class);
        FluidPortBlockEntity el = fluidIn(h, ctrl, -1, 1, 0);
        form(h, be, "液流电池站");
        put(h, at(h, ctrl, F, -2, 0, -1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        el.tank().fill(new TemperedFluid(MiFluids.VANADIUM_ELECTROLYTE.get(), 1000, Temperature.ofCelsius(25)), false);
        BatteryBankLogic logic = (BatteryBankLogic) be.logic();
        h.succeedWhen(() -> {
            check(h, logic.electrolyte() == 1000 && logic.capacity() == 50_000_000L,
                    "1000 mB 电解液应是 50 MJ，实际 " + logic.electrolyte() + " mB / " + logic.capacity() + " J，状态 " + reason(be));
            check(h, logic.stored() > 100_000, "应在充电，实际 " + logic.stored());
        });
    }

    /** 超高压变电站：EHV 进线降压送到 HV 出线。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void ehvSubstationStepsDownToHv(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "ehv_substation", ctrl, F, new int[0]);
        place(h, at(h, ctrl, F, -1, 0, 0), MiPower.EHV_ENERGY_PORT.get(), EnergyPortBlockEntity.class);
        EnergyPortBlockEntity out = place(h, at(h, ctrl, F, 1, 0, 0), MiPower.HV_ENERGY_OUTPUT_PORT.get(), EnergyPortBlockEntity.class);
        form(h, be, "超高压变电站");
        put(h, at(h, ctrl, F, -1, 0, -1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        h.succeedWhen(() -> check(h, out.buffer().stored() > 100_000,
                "HV 出线口应收到降压后的电，实际 " + out.buffer().stored() + "，状态 " + reason(be)));
    }
}
