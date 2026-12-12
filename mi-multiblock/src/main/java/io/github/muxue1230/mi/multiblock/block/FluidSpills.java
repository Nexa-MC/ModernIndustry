package io.github.muxue1230.mi.multiblock.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

/**
 * 控制器拆除时洒出的流体（多方块框架 11.2 #2）：框架只负责把液体放成方块，
 * 有害液体和气体计入区块污染由上层（mi-machines 的环境工程）挂在这里处理。
 */
public final class FluidSpills {
    @FunctionalInterface
    public interface Listener {
        void spilled(ServerLevel level, BlockPos pos, Fluid fluid, long amount);
    }

    private static volatile Listener listener;

    private FluidSpills() {}

    public static void setListener(Listener l) {
        listener = l;
    }

    static void fire(ServerLevel level, BlockPos pos, Fluid fluid, long amount) {
        Listener l = listener;
        if (l != null && amount > 0) l.spilled(level, pos, fluid, amount);
    }
}
