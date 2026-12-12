package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.logic.BatteryBankLogic;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.process.ProcessEvaluator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.F;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.fluidIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.form;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemOut;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.power;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.reason;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.at;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.place;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 阶段 4b（T4 电子与储能）的游戏内测试：单晶炉、晶圆线洁净度、电子级铜、储能站。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class T4GameTests {
    private T4GameTests() {}

    static ItemStack graded(Item item, int n, PurityGrade g) {
        ItemStack s = new ItemStack(item, n);
        s.set(MiDataComponents.PURITY.get(), g);
        return s;
    }

    static boolean isGrade(ItemStack s, PurityGrade g) {
        return s.get(MiDataComponents.PURITY.get()) == g;
    }

    /** 单晶炉：电子级多晶硅 + 石英坩埚拉成电子级单晶硅棒（坩埚不带纯度也不拉低等级）；粗制多晶硅报「输入纯度不足」。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 1600)
    public static void crystalPullerNeedsElectronicPolysilicon(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "crystal_puller", ctrl, F, new int[0]);
        ItemPortBlockEntity in = itemIn(h, ctrl, -1, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, 1, 0, 0);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), 0, 0, 2, 0, 0, 3);
        form(h, be, "单晶炉");
        in.setItem(0, new ItemStack(MiItems.POLYSILICON.get(), 4));
        in.setItem(1, new ItemStack(MiItems.QUARTZ_CRUCIBLE.get(), 1));
        h.runAfterDelay(60, () -> {
            check(h, be.machine().reason().equals(ProcessEvaluator.PURITY_LOW), "粗制多晶硅应报输入纯度不足，实际 " + reason(be));
            in.setItem(0, graded(MiItems.POLYSILICON.get(), 4, PurityGrade.ELECTRONIC));
        });
        h.runAfterDelay(80, () -> h.succeedWhen(() -> check(h,
                out.count(s -> s.is(MiItems.SILICON_BOULE.get()) && isGrade(s, PurityGrade.ELECTRONIC)) == 1,
                "应拉出 1 根电子级单晶硅棒，状态 " + reason(be))));
    }

    /** 晶圆线 2 段：没装过滤单元时洁净度不够；两段各装 1 台后用金刚石线锯切出 8 片晶圆。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 800)
    public static void waferFabNeedsCleanRoom(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        ControllerBlockEntity be = build(h, "wafer_fab", ctrl, F, new int[]{2});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), 2, 0, 0, 2, 0, -1);
        form(h, be, "晶圆线");
        in.setItem(0, graded(MiItems.SILICON_BOULE.get(), 1, PurityGrade.ELECTRONIC));
        in.setItem(1, new ItemStack(MiItems.DIAMOND_WIRE.get(), 1));
        h.runAfterDelay(60, () -> {
            check(h, be.machine().reason().equals(ProcessEvaluator.CLEANLINESS_LOW), "没有过滤单元应报洁净度不足，实际 " + reason(be));
            put(h, at(h, ctrl, F, 0, 1, 2), MiBlocks.HEPA_FILTER.get().defaultBlockState());
            put(h, at(h, ctrl, F, 0, 1, 3), MiBlocks.HEPA_FILTER.get().defaultBlockState());
            form(h, be, "装过滤单元后的晶圆线");
        });
        h.runAfterDelay(80, () -> h.succeedWhen(() -> check(h,
                out.count(s -> s.is(MiItems.SILICON_WAFER.get()) && isGrade(s, PurityGrade.ELECTRONIC)) == 8,
                "应切出 8 片电子级晶圆，状态 " + reason(be))));
    }

    /** 高纯铜锭在电解车间再精炼一次，得到电子级铜。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 800)
    public static void electrolysisMakesElectronicCopper(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "electrolysis_plant", ctrl, F, new int[]{1});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity acid = fluidIn(h, ctrl, 1, 0, 0);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "电解车间");
        in.setItem(0, graded(Items.COPPER_INGOT, 1, PurityGrade.HIGH));
        acid.tank().fill(new TemperedFluid(MiFluids.SULFURIC_ACID.get(), 100, Temperature.ofCelsius(25)), false);
        h.succeedWhen(() -> check(h, out.count(s -> s.is(Items.COPPER_INGOT) && isGrade(s, PurityGrade.ELECTRONIC)) == 1,
                "应得 1 个电子级铜锭，状态 " + reason(be)));
    }

    /** 储能站：MV 进线充电，同时向 MV 出线放电。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void batteryBankChargesAndDischarges(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        ControllerBlockEntity be = build(h, "battery_bank", ctrl, F, new int[]{1});
        place(h, at(h, ctrl, F, -2, 0, 0), MiPower.MV_ENERGY_PORT.get(), EnergyPortBlockEntity.class);
        EnergyPortBlockEntity out = place(h, at(h, ctrl, F, 2, 0, 0), MiPower.MV_ENERGY_OUTPUT_PORT.get(), EnergyPortBlockEntity.class);
        form(h, be, "储能站");
        put(h, at(h, ctrl, F, -2, 0, -1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        BatteryBankLogic logic = (BatteryBankLogic) be.logic();
        h.succeedWhen(() -> {
            check(h, logic.capacity() == 100_000_000L, "1 段应为 100 MJ，实际 " + logic.capacity());
            check(h, out.buffer().stored() > 100_000, "出线口应收到放电，实际 " + out.buffer().stored() + "，状态 " + reason(be));
            check(h, logic.stored() > 100_000, "出线口满了之后应继续充电，实际 " + logic.stored());
        });
    }

    /** 难度曲线规格 4.4：六面顶压机在 1500 °C 以上把石墨 + 铁镍触媒压成工业金刚石。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 1400)
    public static void cubicPressMakesIndustrialDiamond(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "cubic_press", ctrl, F, new int[0]);
        ItemPortBlockEntity in = itemIn(h, ctrl, -1, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, 1, 0, 0);
        power(h, ctrl, MiPower.MV_ENERGY_PORT.get(), 0, 0, 2, 0, 0, 3);
        form(h, be, "六面顶压机");
        ((io.github.muxue1230.mi.machines.logic.ProcessMachineLogic) be.logic()).setTemperature(Temperature.ofCelsius(1550));
        in.setItem(0, new ItemStack(MiItems.GRAPHITE.get(), 1));
        in.setItem(1, new ItemStack(MiItems.FE_NI_CATALYST.get(), 1));
        h.succeedWhen(() -> check(h, out.count(s -> s.is(MiItems.INDUSTRIAL_DIAMOND.get())) == 1,
                "应压出 1 颗工业金刚石，状态 " + reason(be)));
    }

    /** 难度曲线规格 4.4：高压变电站、气体轮机这类控制器要用岩棉、铂铑热电偶，不能再用原来的普通配方。 */
    @GameTest(template = TEMPLATE)
    public static void vanillaMaterialsGateControllers(GameTestHelper h) {
        var rm = h.getLevel().getRecipeManager();
        java.util.function.BiPredicate<String, Item> needs = (id, item) -> rm.byKey(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mi", "crafting/" + id))
                .map(r -> r.value().getIngredients().stream().anyMatch(i -> i.test(new ItemStack(item)))).orElse(false);
        for (String id : List.of("hv_substation_controller", "direct_reduction_furnace_controller", "heat_recovery_boiler_controller")) {
            check(h, needs.test(id, MiItems.ROCK_WOOL.get()), id + " 应要求岩棉");
        }
        for (String id : List.of("gas_turbine_controller", "precision_casting_controller")) {
            check(h, needs.test(id, MiItems.PT_RH_THERMOCOUPLE.get()), id + " 应要求铂铑热电偶");
        }
        check(h, needs.test("cubic_press_controller", MiItems.PT_RH_THERMOCOUPLE.get()), "六面顶压机应要求铂铑热电偶");
        h.succeed();
    }
}
