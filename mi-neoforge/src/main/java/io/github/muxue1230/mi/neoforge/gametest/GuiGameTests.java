package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.machine.MachineStatus;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.gui.GuiDevice;
import io.github.muxue1230.mi.core.gui.GuiWriter;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.gui.DeviceMenu;
import io.github.muxue1230.mi.machines.gui.FacilityMenu;
import io.github.muxue1230.mi.machines.gui.FacilitySync;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.F;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.fluidIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.form;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemIn;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.itemOut;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.power;

/** 界面的服务端部分：槽位对应端口库存、Shift 点击、开关按钮、同步数据。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuiGameTests {
    private GuiGameTests() {}

    @GameTest(template = MvpGameTests.TEMPLATE, timeoutTicks = 100)
    public static void facilityMenuMirrorsPorts(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "electrolysis_plant", ctrl, F, new int[]{2});
        ItemPortBlockEntity in = itemIn(h, ctrl, -2, 0, 0);
        ItemPortBlockEntity out = itemOut(h, ctrl, -1, 0, 0);
        FluidPortBlockEntity acid = fluidIn(h, ctrl, 1, 0, 0);
        power(h, ctrl, MiPower.LV_ENERGY_PORT.get(), -1, 1, 0, -1, 1, -1);
        form(h, be, "电解车间");
        acid.tank().fill(new TemperedFluid(MiFluids.SULFURIC_ACID.get(), 500, Temperature.ofCelsius(25)), false);
        // 停机，免得测试期间开工把阳极板吃掉
        be.machine().turnOff(io.github.muxue1230.mi.api.machine.ReasonCode.STOPPED_BY_USER, h.getLevel().getGameTime());

        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        FacilityMenu menu = new FacilityMenu(1, player.getInventory(), be.getBlockPos(), be, FacilityMenu.layoutOf(be));
        player.getInventory().setItem(0, new ItemStack(MiItems.COPPER_ANODE.get(), 5));
        int hotbar0 = menu.slots.size() - 9;
        menu.quickMoveStack(player, hotbar0);
        check(h, in.count(s -> s.is(MiItems.COPPER_ANODE.get())) == 5, "Shift 点击应把阳极板放进进料口");
        check(h, menu.getSlot(FacilityMenu.IN).getItem().is(MiItems.COPPER_ANODE.get()), "进料槽应显示端口里的物品");
        check(h, !menu.getSlot(FacilityMenu.OUT).mayPlace(new ItemStack(Items.COPPER_INGOT)), "出料槽只能取");
        out.setItem(0, new ItemStack(Items.COPPER_INGOT, 3));
        check(h, menu.getSlot(FacilityMenu.OUT).getItem().getCount() == 3, "出料槽应显示出料口的物品");

        menu.clickMenuButton(player, FacilityMenu.BTN_POWER);
        check(h, be.machine().status() != MachineStatus.OFF, "开机按钮应开机");
        menu.clickMenuButton(player, FacilityMenu.BTN_POWER);
        check(h, be.machine().status() == MachineStatus.OFF, "再按应停机");

        CompoundTag sync = FacilitySync.build(be);
        check(h, sync.getString("state").equals("formed"), "同步数据应有成型状态");
        check(h, sync.getList("fluids", Tag.TAG_COMPOUND).size() == 1
                && sync.getList("fluids", Tag.TAG_COMPOUND).getCompound(0).getLong("amount") == 500, "同步数据应有硫酸液位：" + sync);
        check(h, sync.getList("energy", Tag.TAG_COMPOUND).size() == 1, "同步数据应有能源口");
        check(h, !sync.getList("dp", Tag.TAG_COMPOUND).isEmpty(), "同步数据应有数据点");
        h.succeed();
    }

    @GameTest(template = MvpGameTests.TEMPLATE, timeoutTicks = 100)
    public static void unformedFacilityMenuShowsErrors(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 1);
        ControllerBlockEntity be = build(h, "electrolysis_plant", ctrl, F, new int[]{2});
        h.setBlock(ctrl.offset(0, 1, 1), net.minecraft.world.level.block.Blocks.AIR);
        be.tryForm(null, true);
        CompoundTag sync = FacilitySync.build(be);
        check(h, !sync.getString("state").equals("formed") && !sync.getList("errors", Tag.TAG_STRING).isEmpty(),
                "未成型时应同步错误列表：" + sync);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        FacilityMenu menu = new FacilityMenu(1, player.getInventory(), be.getBlockPos(), be, FacilityMenu.layoutOf(be));
        check(h, !menu.getSlot(FacilityMenu.IN).isActive(), "未成型时没有端口槽");
        h.succeed();
    }

    @GameTest(template = MvpGameTests.TEMPLATE, timeoutTicks = 100)
    public static void deviceMenusExposeContents(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, io.github.muxue1230.mi.logistics.MiLogistics.ITEM_INPUT_PORT.get());
        ItemPortBlockEntity port = (ItemPortBlockEntity) h.getBlockEntity(pos);
        port.setItem(4, new ItemStack(Items.IRON_INGOT, 7));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        DeviceMenu menu = new DeviceMenu(1, player.getInventory(), port.getBlockPos(), port, port.guiSlots(), DeviceMenu.layoutOf(port));
        check(h, menu.deviceSlots() == 9 && menu.getSlot(4).getItem().getCount() == 7, "端口界面应有 9 格并对应库存");

        BlockPos v = new BlockPos(4, 2, 2);
        h.setBlock(v, io.github.muxue1230.mi.logistics.MiLogistics.VALVE.get());
        var valve = (io.github.muxue1230.mi.logistics.pipe.ValveBlock.ValveBlockEntity) h.getBlockEntity(v);
        valve.guiButton(player, 1);
        check(h, valve.opening() == 75, "关小一档应到 75%，实际 " + valve.opening());
        valve.guiText(player, 2, "cooling");
        check(h, valve.label().equals("cooling"), "标签应能在界面里改");
        GuiWriter w = new GuiWriter(h.getLevel().registryAccess());
        ((GuiDevice) valve).writeGui(w);
        check(h, w.build().getList("widgets", Tag.TAG_COMPOUND).size() >= 4, "阀门界面应有液位、开度、按钮、标签");
        h.succeed();
    }
}
