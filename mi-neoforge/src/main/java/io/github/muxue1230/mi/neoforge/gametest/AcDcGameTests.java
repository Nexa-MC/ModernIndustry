package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.CurrentType;
import io.github.muxue1230.mi.machines.MiControl;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.power.BreakerBlock;
import io.github.muxue1230.mi.machines.power.CreativeSourceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 交直流电网（主规格 4.6）：接错电流类型的后果、直流断路器、交直流短路。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AcDcGameTests {
    private AcDcGameTests() {}

    private static BlockPos p(GameTestHelper h, int x) {
        return h.absolutePos(new BlockPos(x, 1, 2));
    }

    private static void source(GameTestHelper h, int x, CurrentType type) {
        put(h, p(h, x), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        ((CreativeSourceBlock.CreativeSourceBlockEntity) h.getLevel().getBlockEntity(p(h, x))).setCurrent(type);
    }

    private static void cable(GameTestHelper h, int x) {
        put(h, p(h, x), ProcessGameTests.line(MiPower.LV_CABLE.get(), Direction.Axis.X));
    }

    private static void breaker(GameTestHelper h, int x, Block b) {
        put(h, p(h, x), b.defaultBlockState().setValue(BreakerBlock.SETTING, 3));
    }

    /** 直流电源接交流电动机，没有保护：电动机烧毁。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void dcBurnsAcMotor(GameTestHelper h) {
        source(h, 1, CurrentType.DC);
        cable(h, 2);
        cable(h, 3);
        put(h, p(h, 4), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        h.succeedWhen(() -> check(h, h.getLevel().getBlockState(p(h, 4)).isAir(), "直流接交流电动机应烧毁"));
    }

    /** 同样接法，中间有直流断路器：跳闸，电动机完好。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void dcBreakerProtectsMotor(GameTestHelper h) {
        source(h, 1, CurrentType.DC);
        cable(h, 2);
        breaker(h, 3, MiControl.LV_DC_BREAKER.get());
        cable(h, 4);
        put(h, p(h, 5), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        h.succeedWhen(() -> {
            check(h, h.getLevel().getBlockState(p(h, 3)).getValue(BreakerBlock.OPEN), "直流断路器应跳闸");
            check(h, h.getLevel().getBlockState(p(h, 5)).is(MiPower.ELECTRIC_MOTOR.get()), "电动机应完好");
        });
    }

    /** 交流断路器装在直流电网里不算保护：不跳闸，电动机照样烧毁。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void acBreakerUselessOnDc(GameTestHelper h) {
        source(h, 1, CurrentType.DC);
        cable(h, 2);
        breaker(h, 3, MiControl.LV_BREAKER.get());
        cable(h, 4);
        put(h, p(h, 5), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        h.succeedWhen(() -> {
            check(h, h.getLevel().getBlockState(p(h, 5)).isAir(), "电动机应烧毁");
            check(h, !h.getLevel().getBlockState(p(h, 3)).getValue(BreakerBlock.OPEN), "交流断路器不应对直流动作");
        });
    }

    /** 交流电源直接接交流电动机：照常运行。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void acRunsMotor(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        cable(h, 2);
        put(h, p(h, 3), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        h.runAfterDelay(60, () -> {
            check(h, h.getLevel().getBlockState(p(h, 3)).is(MiPower.ELECTRIC_MOTOR.get()), "交流电动机接交流应完好");
            h.succeed();
        });
    }

    /** 带电的交流电网和直流电网用电缆接到一起：交汇处那一格电缆烧掉，两张网分开。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void acDcShortBurnsCable(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        for (int x = 2; x <= 6; x++) cable(h, x);
        source(h, 7, CurrentType.DC);
        h.succeedWhen(() -> {
            int burnt = 0;
            for (int x = 2; x <= 6; x++) if (h.getLevel().getBlockState(p(h, x)).isAir()) burnt++;
            check(h, burnt == 1, "应恰好烧掉一格电缆，实际 " + burnt);
        });
    }

    /** 交汇处有直流断路器：断路器跳闸，电缆完好。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void acDcShortTripsDcBreaker(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        cable(h, 2);
        cable(h, 3);
        breaker(h, 4, MiControl.LV_DC_BREAKER.get());
        cable(h, 5);
        cable(h, 6);
        source(h, 7, CurrentType.DC);
        h.succeedWhen(() -> {
            check(h, h.getLevel().getBlockState(p(h, 4)).getValue(BreakerBlock.OPEN), "直流断路器应跳闸");
            for (int x : new int[]{2, 3, 5, 6}) check(h, !h.getLevel().getBlockState(p(h, x)).isAir(), "电缆不应烧掉");
        });
    }
}
