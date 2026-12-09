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

    /**
     * pos 处方块物品能力的只读快照（每格的副本）；没有物品能力时返回 null。
     * side 为 null 时取不分面的能力。
     */
    default java.util.@org.jetbrains.annotations.Nullable List<ItemStack> snapshotItems(ServerLevel level, BlockPos pos,
                                                                                       @org.jetbrains.annotations.Nullable Direction side) {
        return null;
    }

    /**
     * 从 pos 处方块的 side 面取出第一种符合 filter 的物品，最多 max 个。
     *
     * @return 取出的物品（没有则为空）
     */
    default ItemStack extractItem(ServerLevel level, BlockPos pos, Direction side,
                                  java.util.function.Predicate<ItemStack> filter, int max, boolean simulate) {
        return ItemStack.EMPTY;
    }
}
