package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.logic.ProcessMachineLogic;
import io.github.muxue1230.mi.machines.power.ChunkLoaderBlock;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.machines.power.EnergyStorageBlock;
import io.github.muxue1230.mi.machines.power.HeaterBlock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.F;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.form;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.reason;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.at;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.line;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.place;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 能源补全：特高压变电站、超级电容、飞轮、热网。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnergyStorageGameTests {
    private EnergyStorageGameTests() {}

    /** 特高压变电站：UHV 进线降压送到 EHV 出线。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void uhvSubstationStepsDownToEhv(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 1, 2);
        ControllerBlockEntity be = build(h, "uhv_substation", ctrl, F, new int[0]);
        place(h, at(h, ctrl, F, -1, 0, 0), MiPower.UHV_ENERGY_PORT.get(), EnergyPortBlockEntity.class);
        EnergyPortBlockEntity out = place(h, at(h, ctrl, F, 1, 0, 0), MiPower.EHV_ENERGY_OUTPUT_PORT.get(), EnergyPortBlockEntity.class);
        form(h, be, "特高压变电站");
        put(h, at(h, ctrl, F, -1, 0, -1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        h.succeedWhen(() -> check(h, out.buffer().stored() > 100_000,
                "EHV 出线口应收到降压后的电，实际 " + out.buffer().stored() + "，状态 " + reason(be)));
    }

    /** 超级电容：有电时充满余量，断电后给区块加载器供电。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 300)
    public static void supercapacitorRidesThroughOutage(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos gen = new BlockPos(1, 2, 4);
        for (int x = 2; x <= 4; x++) put(h, h.absolutePos(new BlockPos(x, 2, 4)), line(MiPower.LV_CABLE.get(), Direction.Axis.X));
        put(h, h.absolutePos(gen), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        put(h, h.absolutePos(new BlockPos(3, 3, 4)), MiPower.LV_SUPERCAPACITOR.get().defaultBlockState());
        put(h, h.absolutePos(new BlockPos(5, 2, 4)), MiPower.CHUNK_LOADER.get().defaultBlockState());
        var cap = (EnergyStorageBlock.StorageBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(3, 3, 4)));
        var loader = (ChunkLoaderBlock.LoaderBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(5, 2, 4)));
        h.runAfterDelay(60, () -> {
            check(h, cap.stored() > 50_000, "有电时超级电容应在充电，实际 " + cap.stored());
            check(h, loader.loading(), "区块加载器应在工作");
            put(h, h.absolutePos(gen), Blocks.AIR.defaultBlockState());
            long before = cap.stored();
            h.runAfterDelay(120, () -> {
                check(h, loader.loading(), "断电后超级电容应继续给区块加载器供电");
                check(h, cap.stored() < before, "超级电容应在放电：之前 " + before + "，现在 " + cap.stored());
                h.succeed();
            });
        });
    }

    /** 工业 LED 灯：接上 LV 电就亮（亮度 15），断电后熄灭。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void ledLampLightsWhenPowered(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos gen = new BlockPos(1, 2, 4);
        for (int x = 2; x <= 4; x++) put(h, h.absolutePos(new BlockPos(x, 2, 4)), line(MiPower.LV_CABLE.get(), Direction.Axis.X));
        put(h, h.absolutePos(gen), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        BlockPos lampPos = h.absolutePos(new BlockPos(5, 2, 4));
        put(h, lampPos, MiPower.LED_LAMP.get().defaultBlockState());
        h.runAfterDelay(40, () -> {
            check(h, level.getBlockState(lampPos).getLightEmission(level, lampPos) == 15, "通电后 LED 灯应亮度 15");
            put(h, h.absolutePos(gen), Blocks.AIR.defaultBlockState());
            h.runAfterDelay(60, () -> {
                check(h, level.getBlockState(lampPos).getLightEmission(level, lampPos) == 0, "断电后 LED 灯应熄灭");
                h.succeed();
            });
        });
    }

    /** 飞轮：接在传动轴上吃余量储能。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void flywheelStoresShaftPower(GameTestHelper h) {
        put(h, h.absolutePos(new BlockPos(1, 2, 4)), MiPower.CREATIVE_MOTOR.get().defaultBlockState());
        for (int x = 2; x <= 3; x++) put(h, h.absolutePos(new BlockPos(x, 2, 4)), line(MiPower.SHAFT.get(), Direction.Axis.X));
        put(h, h.absolutePos(new BlockPos(4, 2, 4)), MiPower.FLYWHEEL.get().defaultBlockState());
        var fly = (EnergyStorageBlock.StorageBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(4, 2, 4)));
        h.succeedWhen(() -> check(h, fly.stored() > 100_000, "飞轮应储能，实际 " + fly.stored()));
    }

    /** 热网：燃烧加热器经热管把热送进砖砌熔炉的热口，炉子不烧自己的燃料也能升温。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 400)
    public static void heatPipeWarmsFurnace(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 3);
        ControllerBlockEntity be = build(h, "brick_furnace", ctrl, F, new int[0]);
        place(h, at(h, ctrl, F, -1, 0, 0), MiPower.HEAT_PORT.get(), EnergyPortBlockEntity.class);
        form(h, be, "砖砌熔炉");
        var fs = io.github.muxue1230.mi.machines.logic.FacilityStorage.of(h.getLevel(), h.absolutePos(ctrl));
        fs.itemIn().setItem(0, new ItemStack(MiItems.CRUSHED_COPPER_ORE.get(), 3));
        fs.itemIn().setItem(1, new ItemStack(MiItems.CRUSHED_TIN_ORE.get(), 1));
        put(h, at(h, ctrl, F, -1, 0, -1), line(MiPower.HEAT_PIPE.get(), Direction.Axis.Z));
        put(h, at(h, ctrl, F, -1, 0, -2), MiPower.COMBUSTION_HEATER.get().defaultBlockState());
        var heater = (HeaterBlock.HeaterBlockEntity) h.getLevel().getBlockEntity(at(h, ctrl, F, -1, 0, -2));
        heater.setItem(0, new ItemStack(Items.COAL, 16));
        var logic = (ProcessMachineLogic) be.logic();
        h.succeedWhen(() -> check(h, Temperature.toCelsius(logic.temperature()) > 80,
                "热管送热后炉温应升高，实际 " + Temperature.toCelsius(logic.temperature()) + " °C，状态 " + reason(be)));
    }
}
