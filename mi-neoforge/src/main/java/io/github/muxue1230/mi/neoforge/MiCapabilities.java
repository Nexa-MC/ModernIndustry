package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.logistics.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

/** 把 MI 端口暴露为 NeoForge 能力（多方块框架 6.1）。 */
final class MiCapabilities {
    private MiCapabilities() {}

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, MiCapabilities::onRegister);
    }

    private static void onRegister(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MiLogistics.ITEM_PORT_BLOCK_ENTITY.get(),
                (be, side) -> new SidedInvWrapper(be, side != null ? side : Direction.UP));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MiLogistics.FLUID_PORT_BLOCK_ENTITY.get(),
                (be, side) -> new PortFluidHandler(be));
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
}
