package io.github.muxue1230.mi.neoforge.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.gui.GuiDevices;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiControl;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.multiblock.StructureRegistry;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.definition.BlockMatcher;
import io.github.muxue1230.mi.multiblock.definition.Cell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.File;

/**
 * 开发用：带 {@code -Dmi.guiCheck=true} 启动客户端（gradle 任务 runGuiCheck）时，进世界后自动搭一座电解车间、
 * 放阀门和基础控制器，依次打开设施界面、设备界面、Jade 提示、JEI 配方和结构分类并截图到 run/screenshots，然后退出。
 * 正常游戏不会触发。
 */
public final class DevGuiCheck {
    private static int tick = -1;
    private static BlockPos base;

    private DevGuiCheck() {}

    public static void init() {
        if (!Boolean.getBoolean("mi.guiCheck")) return;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static void server(java.util.function.BiConsumer<ServerLevel, ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (sp != null) task.accept(sp.serverLevel(), sp);
        });
    }

    private static void shot(String name) {
        var mc = Minecraft.getInstance();
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            File dir = new File(mc.gameDirectory, "screenshots");
            dir.mkdirs();
            img.writeToFile(new File(dir, "mi_" + name + ".png"));
        } catch (Exception ex) {
            MiConstants.class.getName();
        }
    }

    private static void tick() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        tick++;
        mc.options.pauseOnLostFocus = false;
        switch (tick) {
            case 40 -> server((level, sp) -> {
                sp.setGameMode(GameType.CREATIVE);
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                base = sp.blockPosition().offset(0, 0, -6);
                buildPlant(level, base);
            });
            case 100 -> server((level, sp) -> {
                if (level.getBlockEntity(base) instanceof ControllerBlockEntity be) {
                    be.tryForm(null, true);
                    ControllerBlockEntity.menuOpener.accept(sp, be);
                }
            });
            case 160 -> { shot("facility"); mc.player.closeContainer(); }
            case 180 -> server((level, sp) -> {
                BlockPos v = base.offset(4, 0, 4);
                level.setBlock(v, MiLogistics.VALVE.get().defaultBlockState(), 3);
                GuiDevices.open(sp, level.getBlockEntity(v));
            });
            case 230 -> { shot("valve"); mc.player.closeContainer(); }
            case 250 -> server((level, sp) -> {
                BlockPos c = base.offset(-4, 0, 4);
                level.setBlock(c, MiControl.BASIC_CONTROLLER.get().defaultBlockState(), 3);
                if (level.getBlockEntity(c) instanceof io.github.muxue1230.mi.machines.control.BasicControllerBlock.ControllerBE be) {
                    be.setProgram("if tank.temp > 80 then valve = 0\nif tank.temp < 60 then valve = 100\n");
                }
                GuiDevices.open(sp, level.getBlockEntity(c));
            });
            case 300 -> { shot("controller"); mc.player.closeContainer(); }
            case 302 -> server((level, sp) -> sp.teleportTo(level, base.getX() - 4.5, base.getY() + 3, base.getZ() - 5.5, -35f, 25f));
            case 316 -> shot("formed_world");
            case 320 -> server((level, sp) -> {
                // 看向控制器，让 Jade 显示
                sp.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() - 3.5, 0f, 20f);
            });
            case 380 -> shot("jade");
            case 390 -> server((level, sp) -> {
                // 没有物品端口的设施：储罐，界面应把流体与数据排进主面板
                BlockPos t = base.offset(10, 0, 0);
                var def = StructureRegistry.INSTANCE.get(MiConstants.id("fluid_tank")).orElseThrow();
                Transform tf = new Transform(Direction.NORTH, false);
                int ports = 0;
                for (Cell c : def.layout(new int[]{1})) {
                    BlockState st = stateFor(c.matcher(), Direction.NORTH);
                    if (c.matcher() instanceof BlockMatcher.Port && ports++ < 2) {
                        st = (ports == 1 ? MiLogistics.FLUID_INPUT_PORT : MiLogistics.FLUID_OUTPUT_PORT).get().defaultBlockState();
                    }
                    level.setBlock(tf.apply(t, c.x(), c.y(), c.z()), st, 3);
                }
                sp.teleportTo(level, t.getX() + 0.5, t.getY(), t.getZ() - 3.5, 0f, 20f);
                if (level.getBlockEntity(t) instanceof ControllerBlockEntity be) {
                    be.tryForm(null, true);
                    ControllerBlockEntity.menuOpener.accept(sp, be);
                }
            });
            case 440 -> { shot("facility_compact"); mc.player.closeContainer(); }
            case 445 -> shot("tank_world");
            case 450 -> server((level, sp) -> {
                BlockPos p = base.offset(-8, 0, 0);
                sp.teleportTo(level, p.getX() + 0.5, p.getY(), p.getZ() - 3.5, 0f, 20f);
                level.setBlock(p, MiPower.WATER_PUMP.get().defaultBlockState(), 3);
                GuiDevices.open(sp, level.getBlockEntity(p));
            });
            case 490 -> { shot("pump"); mc.player.closeContainer(); }
            case 500 -> showJei(MiConstants.id("electrolysis"));
            case 540 -> shot("jei_process");
            case 550 -> showJei(MiConstants.id("machining_center"));
            case 590 -> shot("jei_machining");
            case 600 -> showJei(null);
            case 640 -> shot("jei_structure");
            case 700 -> shot("jei_structure2");
            case 720 -> mc.stop();
            default -> {}
        }
    }

    private static void showJei(net.minecraft.resources.ResourceLocation process) {
        if (!ModList.get().isLoaded("jei")) return;
        io.github.muxue1230.mi.neoforge.compat.jei.MiJeiPlugin.showForDev(process);
    }

    /** 与游戏内测试相同的电解车间：2 个电解槽，进料口、出料口、硫酸口、低压能源口 + 创造发电机。 */
    private static void buildPlant(ServerLevel level, BlockPos ctrl) {
        var def = StructureRegistry.INSTANCE.get(MiConstants.id("electrolysis_plant")).orElseThrow();
        Direction f = Direction.NORTH;
        Transform t = new Transform(f, false);
        for (Cell c : def.layout(new int[]{2})) level.setBlock(t.apply(ctrl, c.x(), c.y(), c.z()), stateFor(c.matcher(), f), 3);
        level.setBlock(t.apply(ctrl, -2, 0, 0), MiLogistics.ITEM_INPUT_PORT.get().defaultBlockState(), 3);
        level.setBlock(t.apply(ctrl, -1, 0, 0), MiLogistics.ITEM_OUTPUT_PORT.get().defaultBlockState(), 3);
        level.setBlock(t.apply(ctrl, 1, 0, 0), MiLogistics.FLUID_INPUT_PORT.get().defaultBlockState(), 3);
        level.setBlock(t.apply(ctrl, -1, 1, 0), MiPower.LV_ENERGY_PORT.get().defaultBlockState(), 3);
        level.setBlock(t.apply(ctrl, -1, 1, -1), MiPower.CREATIVE_GENERATOR.get().defaultBlockState(), 3);
        if (level.getBlockEntity(t.apply(ctrl, -2, 0, 0)) instanceof ItemPortBlockEntity in) in.setItem(0, new ItemStack(MiItems.COPPER_ANODE.get(), 16));
        if (level.getBlockEntity(t.apply(ctrl, 1, 0, 0)) instanceof FluidPortBlockEntity acid) {
            acid.tank().fill(new TemperedFluid(MiFluids.SULFURIC_ACID.get(), 8000, Temperature.ofCelsius(25)), false);
        }
    }

    private static BlockState stateFor(BlockMatcher m, Direction facing) {
        return switch (m) {
            case BlockMatcher.Controller ctrl -> ctrl.block().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
            case BlockMatcher.BlockIs b -> b.block().defaultBlockState();
            case BlockMatcher.TagIs tag -> io.github.muxue1230.mi.machines.MiBlocks.MACHINE_CASING.get().defaultBlockState();
            case BlockMatcher.Port port -> stateFor(port.orElse(), facing);
            default -> Blocks.AIR.defaultBlockState();
        };
    }
}
