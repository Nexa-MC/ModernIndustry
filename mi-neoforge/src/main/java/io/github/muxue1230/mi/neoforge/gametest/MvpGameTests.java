package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.api.unit.Units;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.logic.ProcessMachineLogic;
import io.github.muxue1230.mi.material.MiMaterials;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.at;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.place;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** MVP 后半段设施的游戏内测试：有色冶金、控制、物流、加工装配、石化、开局设备。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MvpGameTests {
    static final String TEMPLATE = "empty_9x9";
    static final Direction F = Direction.NORTH;

    private MvpGameTests() {}

    static ItemPortBlockEntity itemIn(GameTestHelper h, BlockPos ctrl, int x, int y, int z) {
        return place(h, at(h, ctrl, F, x, y, z), MiLogistics.ITEM_INPUT_PORT.get(), ItemPortBlockEntity.class);
    }

    static ItemPortBlockEntity itemOut(GameTestHelper h, BlockPos ctrl, int x, int y, int z) {
        return place(h, at(h, ctrl, F, x, y, z), MiLogistics.ITEM_OUTPUT_PORT.get(), ItemPortBlockEntity.class);
    }

    static FluidPortBlockEntity fluidIn(GameTestHelper h, BlockPos ctrl, int x, int y, int z) {
        return place(h, at(h, ctrl, F, x, y, z), MiLogistics.FLUID_INPUT_PORT.get(), FluidPortBlockEntity.class);
    }

    static FluidPortBlockEntity fluidOut(GameTestHelper h, BlockPos ctrl, int x, int y, int z) {
        return place(h, at(h, ctrl, F, x, y, z), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
    }

    /** 能源口 + 正前方（结构外）一台创造模式发电机。 */
    static void power(GameTestHelper h, BlockPos ctrl, net.minecraft.world.level.block.Block port, int x, int y, int z, int fx, int fy, int fz) {
        put(h, at(h, ctrl, F, x, y, z), port.defaultBlockState());
        put(h, at(h, ctrl, F, fx, fy, fz), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
    }

    static void form(GameTestHelper h, ControllerBlockEntity be, String name) {
        check(h, be.tryForm(null, true), name + "应当成型：" + be.lastErrors());
    }

    static String reason(ControllerBlockEntity be) {
        return be.machine().status() + "/" + be.machine().reason().id().getPath();
    }

    static Fluid molten(String material) {
        return MiMaterials.fluid(MiConstants.id(material), MiConstants.id("molten")).orElseThrow().get();
    }

    // ---------------- 有色冶金 ----------------

    @GameTest(template = TEMPLATE, timeoutTicks = 400)
    public static void copperSmelterMakesAnodesAndSulfurDioxide(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "copper_smelter", ctrl, F, new int[0]);
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity gas = fluidOut(h, ctrl, 1, 0, 0);
        form(h, be, "铜锌冶炼炉");
        in.setItem(0, new ItemStack(MiItems.COPPER_CONCENTRATE.get(), 4));
        in.setItem(1, new ItemStack(MiItems.QUARTZ_SAND.get(), 1));
        in.setItem(2, new ItemStack(Items.COAL, 1));
        h.succeedWhen(() -> {
            check(h, out.count(s -> s.is(MiItems.COPPER_ANODE.get())) == 2, "4 铜精矿应炼出 2 粗铜阳极板，状态 " + reason(be));
            check(h, gas.tank().fluid() == MiFluids.SULFUR_DIOXIDE.get() && gas.tank().amount() == 500, "应产 500 mB 二氧化硫");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 800)
    public static void acidPlantNeedsCatalystBed(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 2);
        ControllerBlockEntity be = build(h, "acid_plant", ctrl, F, new int[0]);
        FluidPortBlockEntity so2 = fluidIn(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity air = fluidIn(h, ctrl, 1, 0, 0);
        FluidPortBlockEntity acid = fluidOut(h, ctrl, 0, 0, 2);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), 0, 3, 0, 0, 4, 0);
        check(h, !be.tryForm(null, true), "没有催化床不应成型");
        put(h, at(h, ctrl, F, 0, 1, 1), MiBlocks.CATALYST_BED.get().defaultBlockState());
        form(h, be, "制酸塔");
        so2.tank().fill(new TemperedFluid(MiFluids.SULFUR_DIOXIDE.get(), 1000, Temperature.ofCelsius(300)), false);
        air.tank().fill(new TemperedFluid(MiFluids.COMPRESSED_AIR.get(), 500, Temperature.ofCelsius(25)), false);
        h.succeedWhen(() -> check(h, acid.tank().fluid() == MiFluids.SULFURIC_ACID.get() && acid.tank().amount() == 500,
                "1000 mB 二氧化硫应制成 500 mB 硫酸，实际 " + acid.tank().amount() + "，状态 " + reason(be)));
    }

    /** 电解车间两槽并行：2 块粗铜阳极板电解成 2 个高纯铜锭。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void electrolysisRefinesHighPurityCopper(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "electrolysis_plant", ctrl, F, new int[]{2});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity acid = fluidIn(h, ctrl, 1, 0, 0);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "电解车间");
        in.setItem(0, new ItemStack(MiItems.COPPER_ANODE.get(), 2));
        acid.tank().fill(new TemperedFluid(MiFluids.SULFURIC_ACID.get(), 100, Temperature.ofCelsius(25)), false);
        h.succeedWhen(() -> {
            int n = out.count(s -> s.is(Items.COPPER_INGOT) && s.get(MiDataComponents.PURITY.get()) == PurityGrade.HIGH);
            check(h, n == 2, "应得 2 个高纯铜锭，实际 " + n + "，状态 " + reason(be));
            check(h, acid.tank().amount() == 90, "两批共耗 10 mB 硫酸");
        });
    }

    /** 氯碱电解：盐水 → 烧碱液 + 氯气 + 氢气，三种流体各进一个出料口。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void chlorAlkaliSplitsBrine(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "electrolysis_plant", ctrl, F, new int[]{1});
        itemIn(h, ctrl, -2, 0, 0);
        FluidPortBlockEntity brine = fluidIn(h, ctrl, 1, 0, 0);
        FluidPortBlockEntity[] outs = {fluidOut(h, ctrl, -1, 0, 3), fluidOut(h, ctrl, 0, 0, 3), fluidOut(h, ctrl, 1, 0, 3)};
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "电解车间");
        brine.tank().fill(new TemperedFluid(MiFluids.BRINE.get(), 1000, Temperature.ofCelsius(25)), false);
        h.succeedWhen(() -> {
            java.util.Set<Fluid> got = new java.util.HashSet<>();
            for (FluidPortBlockEntity o : outs) if (o.tank().amount() == 250) got.add(o.tank().fluid());
            check(h, got.equals(java.util.Set.of(MiFluids.CAUSTIC_SODA.get(), MiFluids.CHLORINE.get(), MiFluids.HYDROGEN.get())),
                    "应各得 250 mB 烧碱液、氯气、氢气，实际 " + got + "，状态 " + reason(be));
        });
    }

    /** 氧化铝精炼厂：5 bar 蒸汽压力不够，换 10 bar 后溶出。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 800)
    public static void aluminaRefineryNeedsTenBarSteam(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "alumina_refinery", ctrl, F, new int[]{1});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity soda = fluidIn(h, ctrl, 1, 0, 0);
        FluidPortBlockEntity steam = fluidIn(h, ctrl, 2, 0, 0);
        FluidPortBlockEntity back = fluidOut(h, ctrl, 0, 0, 3);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "氧化铝精炼厂");
        in.setItem(0, new ItemStack(MiItems.BAUXITE_CONCENTRATE.get(), 4));
        soda.tank().fill(new TemperedFluid(MiFluids.CAUSTIC_SODA.get(), 250, Temperature.ofCelsius(25)), false);
        steam.tank().fill(new TemperedFluid(MiFluids.LOW_PRESSURE_STEAM.get(), 1000, Temperature.ofCelsius(180),
                Units.bar(5), TemperedFluid.DEFAULT_PURITY), false);
        h.runAfterDelay(60, () -> {
            check(h, be.machine().reason().id().getPath().equals("pressure_low"), "5 bar 应提示压力不足，实际 " + reason(be));
            steam.tank().drain(null, 1000, false);
            steam.fillExternal(new TemperedFluid(MiFluids.LOW_PRESSURE_STEAM.get(), 1000, Temperature.ofCelsius(180),
                    Units.bar(10), TemperedFluid.DEFAULT_PURITY), false);
        });
        h.succeedWhen(() -> {
            check(h, out.count(s -> s.is(MiItems.ALUMINA.get())) == 2, "应得 2 氧化铝，状态 " + reason(be) + "，蒸汽 " + steam.tank().content());
            check(h, out.count(s -> s.is(MiItems.RED_MUD.get())) == 1, "应得 1 赤泥");
            check(h, back.tank().amount() == 200, "应回收 200 mB 碱液");
        });
    }

    /** 铝电解槽冷启动：有料时用电预热，槽温上升但还不能电解。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 300)
    public static void aluminumPotlinePreheatsElectrically(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "aluminum_smelter", ctrl, F, new int[]{2});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        FluidPortBlockEntity cryo = fluidIn(h, ctrl, 1, 0, 0);
        fluidOut(h, ctrl, -1, 0, 4);
        fluidOut(h, ctrl, 1, 0, 4);
        power(h, ctrl, MiPower.MV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "铝电解槽系列");
        in.setItem(0, new ItemStack(MiItems.ALUMINA.get(), 16));
        in.setItem(1, new ItemStack(MiItems.CARBON_ANODE.get(), 2));
        cryo.tank().fill(new TemperedFluid(MiFluids.MOLTEN_CRYOLITE.get(), 200, Temperature.ofCelsius(1000)), false);
        var logic = (ProcessMachineLogic) be.logic();
        h.succeedWhen(() -> {
            check(h, Temperature.toCelsius(logic.temperature()) > 60, "应用电预热升温，实际 " + Temperature.format(logic.temperature()));
            check(h, in.count(s -> s.is(MiItems.ALUMINA.get())) == 16, "槽温不到 920 °C 不应开始电解");
        });
    }

    /** 铝电解槽在 960 °C 下两槽并行电解，电解放热维持槽温。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 400)
    public static void aluminumPotlineRunsAtTemperature(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "aluminum_smelter", ctrl, F, new int[]{2});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        FluidPortBlockEntity cryo = fluidIn(h, ctrl, 1, 0, 0);
        fluidOut(h, ctrl, -1, 0, 4);
        fluidOut(h, ctrl, 1, 0, 4);
        power(h, ctrl, MiPower.MV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "铝电解槽系列");
        var logic = (ProcessMachineLogic) be.logic();
        logic.setTemperature(Temperature.ofCelsius(960));
        in.setItem(0, new ItemStack(MiItems.ALUMINA.get(), 16));
        in.setItem(1, new ItemStack(MiItems.CARBON_ANODE.get(), 2));
        cryo.tank().fill(new TemperedFluid(MiFluids.MOLTEN_CRYOLITE.get(), 200, Temperature.ofCelsius(1000)), false);
        h.runAfterDelay(300, () -> {
            check(h, in.count(s -> s.is(MiItems.ALUMINA.get())) == 0, "两槽应各投 8 氧化铝开始电解，状态 " + reason(be));
            check(h, Temperature.toCelsius(logic.temperature()) >= 920, "电解中槽温应维持在 920 °C 以上，实际 " + Temperature.format(logic.temperature()));
            h.succeed();
        });
    }
}
