package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** 把 MI 端口暴露为 NeoForge 能力（多方块框架 6.1）。 */
final class MiCapabilities {
    private MiCapabilities() {}

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, MiCapabilities::onRegister);
    }

    private static void onRegister(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, io.github.muxue1230.mi.machines.MiPower.GRID_TIE_CONVERTER_BLOCK_ENTITY.get(),
                (be, side) -> new ConverterEnergy(be));
        io.github.muxue1230.mi.machines.power.GridTieConverterBlock.external = MiCapabilities::pushFe;
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MiLogistics.ITEM_PORT_BLOCK_ENTITY.get(),
                (be, side) -> new PortItemHandler(be));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MiLogistics.FLUID_PORT_BLOCK_ENTITY.get(),
                (be, side) -> new PortFluidHandler(be));
        // 设施控制器：自带存储（进出料口不是必需的）。放入进内部进料格 / 罐，取出取内部出料格 / 罐。
        // 结构里已经有这类端口时控制器不对外暴露，免得旁边经过的管道 / 漏斗把料灌进控制器
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, io.github.muxue1230.mi.multiblock.MiMultiblock.CONTROLLER_BLOCK_ENTITY.get(),
                (be, side) -> {
                    var fs = storage(be);
                    return fs != null && fs.hasItems() && !hasPorts(be, io.github.muxue1230.mi.api.multiblock.PortType.ITEM) ? new StorageItemHandler(be, fs.itemIn(), fs.itemOut()) : null;
                });
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, io.github.muxue1230.mi.multiblock.MiMultiblock.CONTROLLER_BLOCK_ENTITY.get(),
                (be, side) -> {
                    var fs = storage(be);
                    return fs != null && fs.hasFluids() && !hasPorts(be, io.github.muxue1230.mi.api.multiblock.PortType.FLUID) ? new StorageFluidHandler(be, fs.fluidIn(), fs.fluidOut()) : null;
                });
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, io.github.muxue1230.mi.machines.MiTransport.CONVEYOR_BLOCK_ENTITY.get(),
                ConveyorItemHandler::new);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, io.github.muxue1230.mi.machines.MiTransport.BENCH_BLOCK_ENTITY.get(),
                (be, side) -> side == null ? new net.neoforged.neoforge.items.wrapper.InvWrapper(be)
                        : new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(be, side));
    }

    /** 并网变流器的 FE 一面：并入模式只收、送出模式只放（不收）。 */
    record ConverterEnergy(io.github.muxue1230.mi.machines.power.GridTieConverterBlock.ConverterBlockEntity c)
            implements net.neoforged.neoforge.energy.IEnergyStorage {
        @Override public int receiveEnergy(int max, boolean simulate) { return c.receiveExternal(max, simulate); }
        @Override public int extractEnergy(int max, boolean simulate) { return c.extractExternal(max, simulate); }
        @Override public int getEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, c.unitsStored()); }
        @Override public int getMaxEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, c.unitsCapacity()); }
        @Override public boolean canExtract() { return c.exporting(); }
        @Override public boolean canReceive() { return !c.exporting(); }
    }

    /** 送出模式：把变流器里的能量折成 FE 推给相邻的外部设备（不推给别的变流器）。@return 用掉的焦耳（由变流器扣缓冲） */
    private static long pushFe(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, long joules) {
        double perUnit = io.github.muxue1230.mi.machines.power.GridTieConverterBlock.joulesPerUnit
                / (1 - io.github.muxue1230.mi.machines.power.GridTieConverterBlock.loss);
        long left = joules;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            long units = (long) (left / perUnit);
            if (units <= 0) break;
            if (level.getBlockEntity(pos.relative(d)) instanceof io.github.muxue1230.mi.machines.power.GridTieConverterBlock.ConverterBlockEntity) continue;
            var cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(d), d.getOpposite());
            if (cap == null || !cap.canReceive()) continue;
            int n = cap.receiveEnergy((int) Math.min(Integer.MAX_VALUE, units), false);
            left -= Math.min(left, (long) Math.ceil(n * perUnit));
        }
        return joules - left;
    }

    /** 传送带的 IItemHandler：一格，从出口以外的面放入。 */
    record ConveyorItemHandler(io.github.muxue1230.mi.machines.transport.ConveyorBlock.ConveyorBlockEntity belt,
                               net.minecraft.core.Direction side) implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return belt.stack(); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return belt.insert(stack, side, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return belt.extract(amount, simulate); }
        @Override public int getSlotLimit(int slot) { return io.github.muxue1230.mi.machines.transport.ConveyorBlock.MAX_STACK; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
    }

    /** 物品口的 IItemHandler：外部放入 / 取出走 {@link ItemPortBlockEntity} 的对外契约（成型、角色、限速）。 */
    record PortItemHandler(ItemPortBlockEntity port) implements IItemHandler {
        @Override
        public int getSlots() {
            return ItemPortBlockEntity.SIZE;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return port.getItem(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return port.insert(stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack in = port.getItem(slot);
            if (in.isEmpty()) return ItemStack.EMPTY;
            return port.extract(s -> s == in, Math.min(amount, in.getCount()), simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return port.isInput() && port.isFormed();
        }
    }

    /** 流体口的 IFluidHandler：外部注入时读取 mi:temperature 组件，没有则取流体类型的默认温度。 */
    record PortFluidHandler(FluidPortBlockEntity port) implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            TemperedFluid c = port.tank().content();
            return c.isEmpty() ? FluidStack.EMPTY : new FluidStack(c.fluid(), (int) Math.min(Integer.MAX_VALUE, c.amount()));
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) port.tank().capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return port.isInput() && port.tank().accepts(stack.getFluid());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return 0;
            Integer t = resource.get(MiDataComponents.TEMPERATURE.get());
            int temp = t != null ? t : defaultTemperature(resource);
            return (int) port.fillExternal(new TemperedFluid(resource.getFluid(), resource.getAmount(), temp), action.simulate());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || port.tank().fluid() != resource.getFluid()) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            TemperedFluid out = port.drainExternal(maxDrain, action.simulate());
            return out.isEmpty() ? FluidStack.EMPTY : new FluidStack(out.fluid(), (int) out.amount());
        }

        private static int defaultTemperature(FluidStack stack) {
            int kelvin = stack.getFluidType().getTemperature(stack);
            return kelvin > 0 ? Temperature.ofKelvin(kelvin) : Temperature.AMBIENT;
        }
    }

    private static io.github.muxue1230.mi.machines.logic.@org.jetbrains.annotations.Nullable FacilityStorage storage(
            io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide) return null;
        return io.github.muxue1230.mi.machines.logic.FacilityStorage.of(be.getLevel(), be.getBlockPos());
    }

    private static boolean hasPorts(io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity be,
                                    io.github.muxue1230.mi.api.multiblock.PortType type) {
        if (!formed(be)) return false;
        for (var p : be.context().ports()) if (p.type().equals(type)) return true;
        return false;
    }

    private static boolean formed(io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity be) {
        return be.state() == io.github.muxue1230.mi.api.multiblock.StructureState.FORMED;
    }

    /** 设施存储的 IItemHandler：0–8 是进料格（只放），9–17 是出料格（只取）。 */
    record StorageItemHandler(io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity be,
                              ItemPortBlockEntity in, ItemPortBlockEntity out) implements IItemHandler {
        @Override public int getSlots() { return ItemPortBlockEntity.SIZE * 2; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < ItemPortBlockEntity.SIZE ? in.getItem(slot) : out.getItem(slot - ItemPortBlockEntity.SIZE);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot >= ItemPortBlockEntity.SIZE || !formed(be)) return stack;
            ItemStack left = in.insertInternal(stack, simulate);
            if (!simulate && left.getCount() != stack.getCount()) be.setChanged();
            return left;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < ItemPortBlockEntity.SIZE) return ItemStack.EMPTY;
            int i = slot - ItemPortBlockEntity.SIZE;
            ItemStack cur = out.getItem(i);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int n = Math.min(amount, cur.getCount());
            ItemStack got = cur.copyWithCount(n);
            if (!simulate) {
                out.removeItem(i, n);
                be.setChanged();
            }
            return got;
        }

        @Override public int getSlotLimit(int slot) { return 64; }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot < ItemPortBlockEntity.SIZE && formed(be); }
    }

    /** 设施存储的 IFluidHandler：注入进内部进料罐，抽出取内部出料罐。 */
    record StorageFluidHandler(io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity be,
                               java.util.List<FluidPortBlockEntity> in, java.util.List<FluidPortBlockEntity> out) implements IFluidHandler {
        private FluidPortBlockEntity tank(int i) {
            return i < in.size() ? in.get(i) : out.get(i - in.size());
        }

        @Override public int getTanks() { return in.size() + out.size(); }

        @Override
        public FluidStack getFluidInTank(int tank) {
            TemperedFluid c = tank(tank).tank().content();
            return c.isEmpty() ? FluidStack.EMPTY : new FluidStack(c.fluid(), (int) Math.min(Integer.MAX_VALUE, c.amount()));
        }

        @Override public int getTankCapacity(int tank) { return (int) tank(tank).tank().capacity(); }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank < in.size() && formed(be) && tank(tank).tank().accepts(stack.getFluid());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !formed(be)) return 0;
            Integer t = resource.get(MiDataComponents.TEMPERATURE.get());
            int kelvin = resource.getFluidType().getTemperature(resource);
            int temp = t != null ? t : kelvin > 0 ? Temperature.ofKelvin(kelvin) : Temperature.AMBIENT;
            long left = resource.getAmount();
            // 先放进已有同种流体的罐，再放空罐
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (FluidPortBlockEntity p : in) {
                    var tk = p.tank();
                    if (pass == 0 ? (tk.isEmpty() || tk.fluid() != resource.getFluid()) : !tk.isEmpty()) continue;
                    left -= tk.fill(new TemperedFluid(resource.getFluid(), left, temp), action.simulate());
                    if (left <= 0) break;
                }
            }
            int n = (int) (resource.getAmount() - left);
            if (n > 0 && action.execute()) be.setChanged();
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return FluidStack.EMPTY;
            for (FluidPortBlockEntity p : out) {
                if (!p.tank().isEmpty() && p.tank().fluid() == resource.getFluid()) return drainFrom(p, resource.getAmount(), action);
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            for (FluidPortBlockEntity p : out) if (!p.tank().isEmpty()) return drainFrom(p, maxDrain, action);
            return FluidStack.EMPTY;
        }

        private FluidStack drainFrom(FluidPortBlockEntity p, long amount, FluidAction action) {
            TemperedFluid got = p.tank().drain(p.tank().fluid(), amount, action.simulate());
            if (got.isEmpty()) return FluidStack.EMPTY;
            if (action.execute()) be.setChanged();
            return new FluidStack(got.fluid(), (int) got.amount());
        }
    }
}
