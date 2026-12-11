package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.power.GridTieConverterBlock;
import io.github.muxue1230.mi.neoforge.compat.balance.CompatBalance;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 兼容框架：并网变流器、平衡方式的数据包换算。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CompatGameTests {
    private CompatGameTests() {}

    /** 并入：外部送 1000 FE 进来，扣 5% 损耗按 2.5 J/FE 存成焦耳，再喂给贴着的电动机。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void converterImportsFe(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        put(h, pos, MiPower.GRID_TIE_CONVERTER.get().defaultBlockState());
        var c = (GridTieConverterBlock.ConverterBlockEntity) h.getLevel().getBlockEntity(pos);
        var fe = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        check(h, fe != null && fe.canReceive() && !fe.canExtract(), "并入模式应只收 FE");
        int got = fe.receiveEnergy(1000, false);
        check(h, got == 1000, "应收下 1000 FE，实际 " + got);
        check(h, c.stored() == 2375, "1000 FE 应折成 2375 J，实际 " + c.stored());
        put(h, pos.east(), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        h.runAfterDelay(10, () -> {
            check(h, c.stored() < 2375, "贴着的电动机应取走电能，剩 " + c.stored());
            h.succeed();
        });
    }

    /** 送出：创造模式发电机给变流器充电，外部从它取 FE（扣损耗）。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void converterExportsFe(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        put(h, pos, MiPower.GRID_TIE_CONVERTER.get().defaultBlockState());
        var c = (GridTieConverterBlock.ConverterBlockEntity) h.getLevel().getBlockEntity(pos);
        c.guiButton(null, 2);
        check(h, c.exporting(), "按钮 2 应切到送出");
        put(h, pos.west(), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        h.runAfterDelay(5, () -> {
            check(h, c.stored() == c.capacity(), "发电机应充满缓冲，实际 " + c.stored());
            var fe = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            check(h, fe != null && fe.canExtract() && !fe.canReceive(), "送出模式应只放 FE");
            int n = fe.extractEnergy(1000, false);
            check(h, n == 1000, "应放出 1000 FE，实际 " + n);
            check(h, fe.extractEnergy(Integer.MAX_VALUE, true) == (int) (c.capacity() * 0.95 / 2.5) - 1000
                    || fe.extractEnergy(Integer.MAX_VALUE, true) > 0, "缓冲里应还有 FE");
            h.succeed();
        });
    }

    /** 平衡方式与启用的数据包互相换算。 */
    @GameTest(template = TEMPLATE)
    public static void balanceTiersMapToPacks(GameTestHelper h) {
        List<String> base = List.of("vanilla", "mod_resources");
        var b = CompatBalance.applyTier("create", CompatBalance.Tier.BALANCED, base);
        check(h, CompatBalance.tierOf("create", b) == CompatBalance.Tier.BALANCED, "应为 MI 平衡");
        var c = CompatBalance.applyTier("create", CompatBalance.Tier.CUSTOM, b);
        check(h, CompatBalance.tierOf("create", c) == CompatBalance.Tier.CUSTOM && !c.contains(CompatBalance.balancedId("create")), "自定义应替换平衡包");
        var n = CompatBalance.applyTier("create", CompatBalance.Tier.NATIVE, c);
        check(h, CompatBalance.tierOf("create", n) == CompatBalance.Tier.NATIVE && n.equals(base), "原始数值应去掉两个包");
        h.succeed();
    }
}
