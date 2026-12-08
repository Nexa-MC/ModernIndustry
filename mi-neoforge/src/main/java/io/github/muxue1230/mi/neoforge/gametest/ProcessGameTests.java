package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.multiblock.StructureState;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.logic.ProcessMachineLogic;
import io.github.muxue1230.mi.material.MiMaterials;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;

/**
 * 通用加工逻辑 mi:process_machine 与钢铁线前段设施的游戏内测试：端口收发、配方加工、热模型预热、
 * 模块化并行、出料自动推送。
 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProcessGameTests {
    private static final String TEMPLATE = "empty_9x9";

    private ProcessGameTests() {}

    /** 结构坐标（相对控制器，作者朝北）→ 世界坐标。 */
    private static BlockPos at(GameTestHelper helper, BlockPos ctrlRel, Direction facing, int x, int y, int z) {
        return new Transform(facing, false).apply(helper.absolutePos(ctrlRel), x, y, z);
    }

    private static <T> T place(GameTestHelper helper, BlockPos abs, Block block, Class<T> type) {
        helper.getLevel().setBlock(abs, block.defaultBlockState(), 3);
        return type.cast(helper.getLevel().getBlockEntity(abs));
    }

    private static Fluid moltenPigIron() {
        return MiMaterials.fluid(MiConstants.id("pig_iron"), MiConstants.id("molten")).orElseThrow().get();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 400)
    public static void hotStoveTurnsGasIntoHotBlast(GameTestHelper helper) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(helper, "hot_stove", ctrl, Direction.NORTH, new int[0]);
        FluidPortBlockEntity in = place(helper, at(helper, ctrl, Direction.NORTH, -1, 0, 0), MiLogistics.FLUID_INPUT_PORT.get(), FluidPortBlockEntity.class);
        FluidPortBlockEntity out = place(helper, at(helper, ctrl, Direction.NORTH, 1, 0, 0), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
        check(helper, be.tryForm(null, true), "热风炉应当成型：" + be.lastErrors());
        check(helper, in.isFormed() && out.isFormed(), "端口应随结构成型");
        check(helper, in.fillExternal(new io.github.muxue1230.mi.logistics.fluid.TemperedFluid(MiFluids.BLAST_FURNACE_GAS.get(), 3000,
                Temperature.ofCelsius(200)), false) == 3000, "进料口应接收 3000 mB 高炉煤气");
        helper.succeedWhen(() -> {
            check(helper, out.tank().fluid() == MiFluids.HOT_AIR.get() && out.tank().amount() == 3000,
                    "出料口应有 3000 mB 热风，实际 " + out.tank().amount());
            check(helper, Temperature.toCelsius(out.tank().temperature()) > 900, "热风温度应约 1000 °C");
            check(helper, in.tank().isEmpty(), "煤气应用完");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 2000)
    public static void blastFurnacePreheatsAndTapsPigIron(GameTestHelper helper) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        Direction f = Direction.NORTH;
        ControllerBlockEntity be = build(helper, "blast_furnace", ctrl, f, new int[0]);
        ItemPortBlockEntity in = place(helper, at(helper, ctrl, f, -1, 0, 0), MiLogistics.ITEM_INPUT_PORT.get(), ItemPortBlockEntity.class);
        BlockPos outPos = at(helper, ctrl, f, 1, 0, 0);
        place(helper, outPos, MiLogistics.ITEM_OUTPUT_PORT.get(), ItemPortBlockEntity.class);
        FluidPortBlockEntity iron = place(helper, at(helper, ctrl, f, -2, 0, 0), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
        FluidPortBlockEntity gas = place(helper, at(helper, ctrl, f, 2, 0, 0), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
        // 出料口正前方放一个箱子：炉渣应被自动推进去
        BlockPos chestPos = outPos.relative(f);
        helper.getLevel().setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);

        check(helper, !in.canPlaceItem(0, new ItemStack(MiItems.COKE.get())), "未成型时进料口应关闭");
        check(helper, be.tryForm(null, true), "高炉应当成型：" + be.lastErrors());
        check(helper, be.state() == StructureState.FORMED, "状态应为 FORMED");
        check(helper, in.canPlaceItem(0, new ItemStack(MiItems.COKE.get())), "成型后进料口应开放");

        in.setItem(0, new ItemStack(MiItems.IRON_CONCENTRATE.get(), 16));
        in.setItem(1, new ItemStack(MiItems.COKE.get(), 64));
        in.setItem(2, new ItemStack(MiBlocks.LIMESTONE.get(), 4));

        helper.succeedWhen(() -> {
            ProcessMachineLogic logic = (ProcessMachineLogic) be.logic();
            check(helper, logic != null, "应有加工逻辑");
            check(helper, iron.tank().fluid() == moltenPigIron() && iron.tank().amount() >= 1152 * 2,
                    "应出两炉铁水，实际 " + iron.tank().amount() + " mB，炉温 " + Temperature.format(logic.temperature())
                            + "，状态 " + be.machine().status() + "/" + be.machine().reason().id());
            check(helper, gas.tank().fluid() == MiFluids.BLAST_FURNACE_GAS.get() && gas.tank().amount() >= 4000, "应有高炉煤气");
            Container chest = (Container) helper.getLevel().getBlockEntity(chestPos);
            int slag = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                if (chest.getItem(i).is(MiItems.SLAG.get())) slag += chest.getItem(i).getCount();
            }
            check(helper, slag == 4, "箱子里应有 4 个炉渣，实际 " + slag);
            check(helper, logic.temperature() >= Temperature.ofCelsius(1200), "炉温应保持在出铁温度以上");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1500)
    public static void cokeOvenRunsChambersInParallel(GameTestHelper helper) {
        BlockPos ctrl = new BlockPos(4, 1, 1);
        Direction f = Direction.NORTH;
        ControllerBlockEntity be = build(helper, "coke_oven", ctrl, f, new int[]{2});
        ItemPortBlockEntity in = place(helper, at(helper, ctrl, f, -1, 0, 0), MiLogistics.ITEM_INPUT_PORT.get(), ItemPortBlockEntity.class);
        ItemPortBlockEntity out = place(helper, at(helper, ctrl, f, 1, 0, 0), MiLogistics.ITEM_OUTPUT_PORT.get(), ItemPortBlockEntity.class);
        FluidPortBlockEntity tar = place(helper, at(helper, ctrl, f, 0, 1, 0), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
        place(helper, at(helper, ctrl, f, 0, 3, 0), MiLogistics.FLUID_OUTPUT_PORT.get(), FluidPortBlockEntity.class);
        check(helper, be.tryForm(null, true), "焦炉应当成型：" + be.lastErrors());
        check(helper, be.context().segmentCount() == 2, "应有 2 个炉室");
        // 跳过点炉：直接设到炼焦温度
        ((ProcessMachineLogic) be.logic()).setTemperature(Temperature.ofCelsius(1100));
        in.setItem(0, new ItemStack(Items.COAL, 16));

        helper.succeedWhen(() -> {
            int coke = out.count(s -> s.is(MiItems.COKE.get()));
            check(helper, coke == 12, "两个炉室一批应出 12 焦炭，实际 " + coke);
            check(helper, in.count(s -> true) == 0, "16 煤应全部投入");
            check(helper, tar.tank().amount() > 0, "应有煤焦油或焦炉煤气");
        });
    }
}
