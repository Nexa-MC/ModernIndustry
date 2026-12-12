package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.machines.MiTransport;
import io.github.muxue1230.mi.machines.transport.ConveyorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 物流与控制补全：传送带三档等。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LogisticsGameTests {
    private LogisticsGameTests() {}

    /** 三条 3 格长的传送带并排，同时放上物品：极速带最先送完，普通带最慢。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void conveyorTiersMoveAtTheirSpeed(GameTestHelper h) {
        Block[] tiers = {MiTransport.CONVEYOR.get(), MiTransport.FAST_CONVEYOR.get(), MiTransport.EXPRESS_CONVEYOR.get()};
        ConveyorBlock.ConveyorBlockEntity[][] belts = new ConveyorBlock.ConveyorBlockEntity[3][3];
        for (int row = 0; row < 3; row++) {
            for (int x = 0; x < 3; x++) {
                BlockPos p = h.absolutePos(new BlockPos(1 + x, 1, 1 + 2 * row));
                put(h, p, tiers[row].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
                belts[row][x] = (ConveyorBlock.ConveyorBlockEntity) h.getLevel().getBlockEntity(p);
            }
            belts[row][0].insert(new ItemStack(Items.IRON_INGOT), null, false);
        }
        check(h, belts[2][0].ticksPerBlock() == 2 && belts[1][0].ticksPerBlock() == 4 && belts[0][0].ticksPerBlock() == 8,
                "三档速度应为 8 / 4 / 2 tick 一格");
        // 极速带 3 格最多约 3 × 3 tick；普通带 3 格要 27 tick 左右
        h.runAfterDelay(14, () -> {
            check(h, onBelt(belts[2]) == 0, "极速带 14 tick 内应已送完 3 格");
            check(h, onBelt(belts[0]) == 1, "普通带 14 tick 时物品应还在带上");
            h.runAfterDelay(40, () -> {
                check(h, onBelt(belts[1]) == 0 && onBelt(belts[0]) == 0, "快速带和普通带最终也应送完");
                h.succeed();
            });
        });
    }

    private static int onBelt(ConveyorBlock.ConveyorBlockEntity[] row) {
        int n = 0;
        for (var b : row) n += b.stack().getCount();
        return n;
    }
}
