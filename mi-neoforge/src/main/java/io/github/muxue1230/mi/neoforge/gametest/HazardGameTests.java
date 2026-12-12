package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.CurrentType;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.effect.ContactHazards;
import io.github.muxue1230.mi.machines.power.CreativeSourceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 接触反应：带电裸导线电击、绝缘电缆安全、转动的传动轴、化工流体、熔融金属。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HazardGameTests {
    private HazardGameTests() {}

    private static BlockPos p(GameTestHelper h, int x) {
        return h.absolutePos(new BlockPos(x, 1, 2));
    }

    /** 电源 x1 + 电缆 x2..x4；x3 处放一只猪。 */
    private static Pig energized(GameTestHelper h, Block cable) {
        put(h, p(h, 1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        ((CreativeSourceBlock.CreativeSourceBlockEntity) h.getLevel().getBlockEntity(p(h, 1))).setCurrent(CurrentType.AC);
        for (int x = 2; x <= 4; x++) put(h, p(h, x), ProcessGameTests.line(cable, Direction.Axis.X));
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 2));
        pig.setNoGravity(true);
        return pig;
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void bareHvLineShocks(GameTestHelper h) {
        Pig pig = energized(h, MiPower.HV_CABLE.get());
        h.runAfterDelay(25, () -> {
            float before = pig.getHealth();
            ContactHazards.check(h.getLevel(), pig);
            check(h, pig.getHealth() < before, "带电的高压裸导线应电击，血量 " + before + " → " + pig.getHealth());
            check(h, pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "电击后应减速");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void insulatedLvCableIsSafe(GameTestHelper h) {
        Pig pig = energized(h, MiPower.LV_CABLE.get());
        h.runAfterDelay(25, () -> {
            float before = pig.getHealth();
            ContactHazards.check(h.getLevel(), pig);
            check(h, pig.getHealth() == before, "低压绝缘电缆不应电击");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void deadHvLineIsSafe(GameTestHelper h) {
        for (int x = 2; x <= 4; x++) put(h, p(h, x), ProcessGameTests.line(MiPower.HV_CABLE.get(), Direction.Axis.X));
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 2));
        h.runAfterDelay(25, () -> {
            float before = pig.getHealth();
            ContactHazards.check(h.getLevel(), pig);
            check(h, pig.getHealth() == before, "不带电的导线不应电击");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void acidBurnsAndPoisons(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        put(h, at, MiFluids.SULFURIC_ACID.get().defaultFluidState().createLegacyBlock());
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4));
        h.runAfterDelay(5, () -> {
            float before = pig.getHealth();
            ContactHazards.check(h.getLevel(), pig);
            check(h, pig.getHealth() < before && pig.hasEffect(MobEffects.POISON), "硫酸应灼伤并中毒");
            h.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void moltenMetalIgnites(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        put(h, at, MvpGameTests.molten("copper").defaultFluidState().createLegacyBlock());
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 4));
        h.runAfterDelay(2, () -> {
            ContactHazards.check(h.getLevel(), pig);
            check(h, pig.isOnFire() || !pig.isAlive(), "熔融金属应点燃");
            h.succeed();
        });
    }

    /** 传动轴：有动力时外观在转（powered），动力撤掉后停下。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void shaftShowsSpinning(GameTestHelper h) {
        put(h, p(h, 1), MiPower.CREATIVE_MOTOR.get().defaultBlockState());
        for (int x = 2; x <= 4; x++) put(h, p(h, x), ProcessGameTests.line(MiPower.SHAFT.get(), Direction.Axis.X));
        var powered = net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;
        h.runAfterDelay(30, () -> {
            check(h, h.getLevel().getBlockState(p(h, 3)).getValue(powered), "有动力时传动轴应在转");
            check(h, h.getLevel().getBlockEntity(p(h, 3)) instanceof io.github.muxue1230.mi.machines.power.ShaftBlock.ShaftBlockEntity be && be.rpm() > 0,
                    "轴的方块实体应拿到转速");
            put(h, p(h, 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            h.runAfterDelay(80, () -> {
                check(h, !h.getLevel().getBlockState(p(h, 3)).getValue(powered), "动力撤掉后传动轴应停");
                check(h, h.getLevel().getBlockEntity(p(h, 3)) instanceof io.github.muxue1230.mi.machines.power.ShaftBlock.ShaftBlockEntity be && be.rpm() == 0,
                        "停转后方块实体转速应为 0");
                h.succeed();
            });
        });
    }
}
