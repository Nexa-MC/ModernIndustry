package io.github.muxue1230.mi.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * 与相邻方块交换物品和流体（加载器各自的能力系统）。MI 自己的端口会在调用这里之前直接处理，
 * 这样同模组设备之间能保留流体温度。
 */
public interface Transfer {
    /**
     * 把物品塞进 pos 处方块的 side 面。
     *
     * @return 没能放进去的剩余部分
     */
    ItemStack insertItem(ServerLevel level, BlockPos pos, Direction side, ItemStack stack, boolean simulate);

    /**
     * 把流体注入 pos 处方块的 side 面。其他模组的容器不记录温度，跨模组传输后温度信息丢失。
     *
     * @return 实际接收的 mB
     */
    long insertFluid(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long amount, int temperature, boolean simulate);
}
