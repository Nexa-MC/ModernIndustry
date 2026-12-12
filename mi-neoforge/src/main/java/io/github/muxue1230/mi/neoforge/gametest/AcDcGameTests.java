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

    // ---------------- 第 2 批：变换设备 ----------------

    private static io.github.muxue1230.mi.machines.power.GridTieConverterBlock.ConverterBlockEntity dcSink(GameTestHelper h, int x) {
        put(h, p(h, x), MiPower.GRID_TIE_CONVERTER.get().defaultBlockState());
        var c = (io.github.muxue1230.mi.machines.power.GridTieConverterBlock.ConverterBlockEntity) h.getLevel().getBlockEntity(p(h, x));
        c.guiButton(null, 2);  // 送出：从现代工业电网取电
        c.guiButton(null, 3);  // 直流
        return c;
    }

    private static void cabinet(GameTestHelper h, int x, Block b) {
        put(h, p(h, x), b.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    /** 交流 → 整流柜 → 直流负载（变流器直流送出）：负载收到电、完好。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void rectifierCabinetFeedsDc(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        cable(h, 2);
        cabinet(h, 3, MiPower.RECTIFIER_CABINET.get());
        cable(h, 4);
        var sink = dcSink(h, 5);
        h.succeedWhen(() -> check(h, sink.stored() > 0, "直流负载应收到整流柜的电"));
    }

    /** 直流发电机：创造模式电动机带轴 → 直流发电机 → 直流负载。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void dcGeneratorFromShaft(GameTestHelper h) {
        put(h, p(h, 1), MiPower.CREATIVE_MOTOR.get().defaultBlockState());
        put(h, p(h, 2), ProcessGameTests.line(MiPower.SHAFT.get(), Direction.Axis.X));
        cabinet(h, 3, MiPower.DC_GENERATOR.get());
        cable(h, 4);
        var sink = dcSink(h, 5);
        h.succeedWhen(() -> check(h, sink.stored() > 0, "直流发电机应向直流负载送电"));
    }

    /** 跟网逆变柜：交流侧没有构网电源时不输出；接上构网电源后输出。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void inverterNeedsGridForming(GameTestHelper h) {
        source(h, 1, CurrentType.DC);
        cable(h, 2);
        cabinet(h, 3, MiPower.INVERTER_CABINET.get());
        cable(h, 4);
        cable(h, 5);
        put(h, p(h, 6), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        var inv = (io.github.muxue1230.mi.machines.power.ConversionCabinetBlock.CabinetBlockEntity) h.getLevel().getBlockEntity(p(h, 3));
        h.runAfterDelay(60, () -> {
            check(h, inv.power() == 0, "没有构网电源时逆变柜不应输出，实际 " + inv.power());
            BlockPos grid = h.absolutePos(new BlockPos(5, 1, 3));
            put(h, grid, MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
            ((CreativeSourceBlock.CreativeSourceBlockEntity) h.getLevel().getBlockEntity(grid)).setCurrent(CurrentType.AC);
        });
        h.succeedWhen(() -> {
            check(h, h.getTick() > 60, "等接上构网电源");
            check(h, inv.power() > 0, "接上构网电源后逆变柜应输出");
            check(h, h.getLevel().getBlockState(p(h, 6)).is(MiPower.ELECTRIC_MOTOR.get()), "电动机应完好");
        });
    }

    /** 整流站（多方块）：MV 进线口有交流电，MV 出线口送出直流。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void rectifierStationConverts(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 4);
        var be = MultiblockGameTests.build(h, "rectifier_station", ctrl, MvpGameTests.F, new int[0]);
        var in = ProcessGameTests.place(h, ProcessGameTests.at(h, ctrl, MvpGameTests.F, -1, 0, 0), MiPower.MV_ENERGY_PORT.get(),
                io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity.class);
        var out = ProcessGameTests.place(h, ProcessGameTests.at(h, ctrl, MvpGameTests.F, 1, 0, 0), MiPower.MV_ENERGY_OUTPUT_PORT.get(),
                io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity.class);
        MvpGameTests.form(h, be, "整流站");
        h.succeedWhen(() -> {
            in.accept(in.demand(), 0);
            check(h, in.currentType() == CurrentType.AC && out.currentType() == CurrentType.DC, "进线交流、出线直流");
            check(h, out.buffer().stored() > 0, "出线口应有电，状态 " + MvpGameTests.reason(be));
        });
    }

    /** 直流换流站：默认整流；逆变时进出线类型对调。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 20)
    public static void hvdcStationReverses(GameTestHelper h) {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("reversible", true);
        tag.putString("current_in", "ac");
        tag.putString("current_out", "dc");
        var logic = new io.github.muxue1230.mi.machines.logic.PowerConversionLogic(tag);
        check(h, logic.currentIn() == CurrentType.AC && logic.currentOut() == CurrentType.DC, "默认整流");
        var save = new net.minecraft.nbt.CompoundTag();
        save.putBoolean("inverting", true);
        logic.load(save, h.getLevel().registryAccess());
        check(h, logic.currentIn() == CurrentType.DC && logic.currentOut() == CurrentType.AC, "逆变时对调");
        h.succeed();
    }

    // ---------------- 第 3 批：同期并网 ----------------

    private static CreativeSourceBlock.CreativeSourceBlockEntity src(GameTestHelper h, int x) {
        return (CreativeSourceBlock.CreativeSourceBlockEntity) h.getLevel().getBlockEntity(p(h, x));
    }

    /** 两个交流电源，中间一个断开的断路器：A x1 — x2 — [x3] — x4 — B x5。 */
    private static void twoSystems(GameTestHelper h, boolean relay) {
        source(h, 1, CurrentType.AC);
        cable(h, 2);
        put(h, p(h, 3), MiControl.LV_BREAKER.get().defaultBlockState().setValue(BreakerBlock.SETTING, 3).setValue(BreakerBlock.OPEN, true));
        cable(h, 4);
        source(h, 5, CurrentType.AC);
        if (relay) put(h, p(h, 3).above(), MiControl.SYNC_CHECK_RELAY.get().defaultBlockState());
    }

    private static boolean open(GameTestHelper h) {
        return h.getLevel().getBlockState(p(h, 3)).getValue(BreakerBlock.OPEN);
    }

    /** PMU：两张没连在一起的交流电网各贴一台，B 移相 90° 后两台的绝对相角差 90°（PHASE 是 0.1°）。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void pmuMeasuresPhaseAcrossGrids(GameTestHelper h) {
        twoSystems(h, false);
        put(h, p(h, 2).above(), MiPower.PMU.get().defaultBlockState());
        put(h, p(h, 4).above(), MiPower.PMU.get().defaultBlockState());
        h.runAfterDelay(25, () -> {
            src(h, 5).shiftPhase(90);
            h.runAfterDelay(6, () -> {
                var a = (io.github.muxue1230.mi.machines.power.PmuBlock.PmuBlockEntity) h.getLevel().getBlockEntity(p(h, 2).above());
                var b = (io.github.muxue1230.mi.machines.power.PmuBlock.PmuBlockEntity) h.getLevel().getBlockEntity(p(h, 4).above());
                check(h, a.measuring() && b.measuring(), "两台 PMU 都应量到相量");
                check(h, Math.abs(a.readControl("FREQ") - 50) < 0.01, "频率应为 50 Hz，实际 " + a.readControl("FREQ"));
                double d = b.readControl("PHASE") - a.readControl("PHASE");
                d = ((d + 1800) % 3600 + 3600) % 3600 - 1800;
                check(h, Math.abs(d - 900) <= 2, "两台 PMU 的相角差应为 90.0°，实际 " + d / 10);
                h.succeed();
            });
        });
    }

    /** 微波中继：两台对着的中继把两段数据线缆连成一个网络；中间放一块石头就断。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void microwaveRelayLinksDataNetwork(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos cable = h.absolutePos(new BlockPos(0, 1, 6));
        put(h, cable, MiControl.DATA_CABLE.get().defaultBlockState());
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        put(h, h.absolutePos(new BlockPos(1, 1, 6)), MiControl.MICROWAVE_RELAY.get().defaultBlockState().setValue(facing, Direction.EAST));
        put(h, h.absolutePos(new BlockPos(8, 1, 6)), MiControl.MICROWAVE_RELAY.get().defaultBlockState().setValue(facing, Direction.WEST));
        BlockPos sensorPos = h.absolutePos(new BlockPos(8, 2, 6));
        put(h, sensorPos, MiControl.TEMPERATURE_SENSOR.get().defaultBlockState().setValue(facing, Direction.UP));
        var sensor = level.getBlockEntity(sensorPos);
        var found = io.github.muxue1230.mi.machines.control.DataNetwork.collect(level, cable);
        check(h, found.contains(sensor), "经微波中继应找到 7 格外的传感器");
        put(h, h.absolutePos(new BlockPos(5, 1, 6)), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        found = io.github.muxue1230.mi.machines.control.DataNetwork.collect(level, cable);
        check(h, !found.contains(sensor), "中间挡了一块石头，微波中继应断开");
        h.succeed();
    }

    /** 相角差 90°、有同期继电器：拒绝合闸。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void syncRelayRefusesClose(GameTestHelper h) {
        twoSystems(h, true);
        h.runAfterDelay(25, () -> {
            src(h, 5).shiftPhase(90);
            boolean closed = BreakerBlock.tryClose(h.getLevel(), p(h, 3), null);
            check(h, !closed && open(h), "相角差 90° 时同期继电器应拒绝合闸");
            check(h, src(h, 1).lastUnsynchronized() < 0 && src(h, 5).lastUnsynchronized() < 0, "拒绝合闸不应造成损坏");
            h.succeed();
        });
    }

    /** 同相、同频：合闸成功，不算非同期。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void inPhaseCloses(GameTestHelper h) {
        twoSystems(h, true);
        h.runAfterDelay(25, () -> {
            var c = io.github.muxue1230.mi.machines.power.GridSync.across(h.getLevel(), p(h, 3));
            check(h, c != null && c.ok(), "同相应满足合闸条件，实际 " + c);
            check(h, BreakerBlock.tryClose(h.getLevel(), p(h, 3), null) && !open(h), "应合上");
            check(h, src(h, 1).lastUnsynchronized() < 0 && src(h, 5).lastUnsynchronized() < 0, "同期合闸不应损坏");
            h.succeed();
        });
    }

    /** 没有同期继电器、相角差 45°：照样合上，并入的一方记下 45°。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void unsynchronizedCloseDamages(GameTestHelper h) {
        twoSystems(h, false);
        h.runAfterDelay(25, () -> {
            src(h, 5).shiftPhase(45);
            check(h, BreakerBlock.tryClose(h.getLevel(), p(h, 3), null) && !open(h), "没有继电器时应合上");
            double d = Math.max(src(h, 1).lastUnsynchronized(), src(h, 5).lastUnsynchronized());
            check(h, Math.abs(d - 45) < 2, "并入一方应经历约 45° 的非同期合闸，实际 " + d);
            h.succeed();
        });
    }

    /** 同步表：读出相角差、频率差，不满足时不亮、不出红石。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void synchroscopeReads(GameTestHelper h) {
        twoSystems(h, false);
        BlockPos scopePos = p(h, 3).north();
        put(h, scopePos, MiPower.SYNCHROSCOPE.get().defaultBlockState());
        var scope = (io.github.muxue1230.mi.machines.power.SynchroscopeBlock.ScopeBlockEntity) h.getLevel().getBlockEntity(scopePos);
        h.runAfterDelay(20, () -> {
            src(h, 5).shiftPhase(-60);
            src(h, 5).setFrequencyOffset(0.5);
        });
        h.succeedWhen(() -> {
            check(h, h.getTick() > 30, "等测量");
            check(h, Math.abs(scope.readControl("DF") - 0.5) < 0.01 || Math.abs(scope.readControl("DF") + 0.5) < 0.01,
                    "频率差应约 0.5 Hz，实际 " + scope.readControl("DF"));
            check(h, scope.readControl("ALLOW") == 0, "不满足条件时不应允许合闸");
            check(h, h.getLevel().getSignal(scopePos.north(), Direction.NORTH) == 0, "不满足条件时不出红石");
        });
    }

    /** 同一张网里的两个构网电源互相锁定：频率、相位一致。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void sourcesLockInOneGrid(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        cable(h, 2);
        cable(h, 3);
        source(h, 4, CurrentType.AC);
        h.runAfterDelay(5, () -> src(h, 4).shiftPhase(120));
        h.succeedWhen(() -> {
            check(h, h.getTick() > 30, "等锁定");
            long now = h.getLevel().getGameTime();
            double d = Math.abs(src(h, 1).phaseState().phase(now) - src(h, 4).phaseState().phase(now));
            d = Math.min(d, 360 - d);
            check(h, d < 1, "同一电网里的构网电源应同相，差 " + d);
        });
    }

    /** 发电机：无保护时 45° 非同期合闸，发电机损毁、原动机 −50%；有保护时只 −5% 并闭锁。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 20)
    public static void generatorDamageTable(GameTestHelper h) {
        var g = new io.github.muxue1230.mi.machines.logic.GeneratorSync(3000);
        var blades = new io.github.muxue1230.mi.core.machine.WearState("blades", 1000);
        g.unsynchronizedClose(45, () -> {}, blades);
        check(h, g.generator().isWornOut(), "45° 应烧毁发电机");
        check(h, Math.abs(blades.remaining() - 0.5) < 0.01, "原动机应 −50%，剩 " + blades.remaining());
        var g2 = new io.github.muxue1230.mi.machines.logic.GeneratorSync(3000);
        var b2 = new io.github.muxue1230.mi.core.machine.WearState("blades", 1000);
        g2.unsynchronizedClose(20, () -> {}, b2);
        check(h, Math.abs(g2.generator().remaining() - 0.8) < 0.01 && Math.abs(b2.remaining() - 0.9) < 0.01, "20°：发电机 −20%、原动机 −10%");
        h.succeed();
    }

    /** 低频减载：系统频率掉到 48.2 Hz（额定 50 Hz 的 96%）时切掉 1/4 负荷，回到额定后恢复。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void underFrequencySheds(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        for (int x = 2; x <= 6; x++) cable(h, x);
        for (int x = 2; x <= 5; x++) put(h, p(h, x).north(), MiPower.ELECTRIC_MOTOR.get().defaultBlockState());
        var nets = io.github.muxue1230.mi.machines.power.LineNetworks.get(h.getLevel());
        h.runAfterDelay(30, () -> {
            var net = nets.netAt(p(h, 3));
            check(h, net != null && net.shedFraction() == 0, "额定频率下不减载");
            src(h, 1).setFrequencyOffset(-1.8);
        });
        h.runAfterDelay(80, () -> {
            var net = nets.netAt(p(h, 3));
            check(h, net != null && net.shedFraction() == 0.25, "48.2 Hz 应切 1/4 负荷，实际 " + (net == null ? "无网" : net.shedFraction()));
            src(h, 1).setFrequencyOffset(-3);
        });
        h.runAfterDelay(130, () -> {
            check(h, nets.netAt(p(h, 3)).shedFraction() == 0.5, "47 Hz 应切一半负荷");
            src(h, 1).setFrequencyOffset(0);
        });
        h.runAfterDelay(180, () -> {
            check(h, nets.netAt(p(h, 3)).shedFraction() == 0, "频率恢复后负荷应恢复");
            h.succeed();
        });
    }

    /** 逆功率：并网后的发电机没有进汽。没有保护时从电网吸电，有保护时跳闸闭锁。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 20)
    public static void reversePowerTrips(GameTestHelper h) {
        var g = new io.github.muxue1230.mi.machines.logic.GeneratorSync(3000);
        check(h, !g.gridLocked(h.getLevel().getGameTime()), "没锁到系统上不算并网");
        g.lockTo(src0(h), h.getLevel().getGameTime());
        check(h, g.gridLocked(h.getLevel().getGameTime()), "锁到系统上算并网");
        g.reversePowerTrip();
        check(h, !g.canGenerate() && g.lockedOut(), "逆功率保护应跳闸闭锁");
        // 闭锁到时自动解除（机组逻辑要照常 tick，故障锁死的话这里永远走不到）
        g.tick(h.getLevel(), java.util.List.of(), 0, io.github.muxue1230.mi.machines.logic.GeneratorSync.LOCKOUT_TICKS);
        check(h, g.canGenerate() && !g.lockedOut(), "闭锁 30 s 后应自动解除");
        h.succeed();
    }

    private static io.github.muxue1230.mi.machines.power.PhaseSource src0(GameTestHelper h) {
        source(h, 1, CurrentType.AC);
        return src(h, 1).phaseSource();
    }

    /** 游戏规则 miGridFrequency = 60：交流电源按 60 Hz 走。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void ruleSetsSixtyHertz(GameTestHelper h) {
        var rule = h.getLevel().getGameRules().getRule(java.util.Objects.requireNonNull(io.github.muxue1230.mi.machines.power.GridSync.FREQUENCY_RULE));
        rule.set(60, h.getLevel().getServer());
        source(h, 1, CurrentType.AC);
        h.runAfterDelay(10, () -> {
            double f = src(h, 1).phaseState().frequency(h.getLevel().getGameTime());
            rule.set(50, h.getLevel().getServer());
            check(h, Math.abs(f - 60) < 1e-6, "应为 60 Hz，实际 " + f);
            h.succeed();
        });
    }
}
