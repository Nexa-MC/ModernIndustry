package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.platform.FluidHandle;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.List;

/** 客户端代码读取已注册流体的入口（NeoForgeFluids 是包内私有的）。 */
public final class NeoForgeFluidAccess {
    private NeoForgeFluidAccess() {}

    public static List<? extends FluidHandle> handles() {
        return NeoForgeFluids.all();
    }

    public static FluidType type(FluidHandle h) {
        return ((NeoForgeFluids.Handle) h).type();
    }
}
