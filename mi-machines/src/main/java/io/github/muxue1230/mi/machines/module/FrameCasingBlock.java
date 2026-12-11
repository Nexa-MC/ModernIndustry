package io.github.muxue1230.mi.machines.module;

import io.github.muxue1230.mi.multiblock.block.CasingBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 钢结构框架：空心型钢梁。梁贴着方块边界的面带 cullface；框架本身不遮挡（noOcclusion），
 * 所以相邻两块框架之间重合的梁面要在这里剔除，否则框架阵列内部会多画一层层梁面并闪烁。
 */
public class FrameCasingBlock extends CasingBlock {
    public FrameCasingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }
}
