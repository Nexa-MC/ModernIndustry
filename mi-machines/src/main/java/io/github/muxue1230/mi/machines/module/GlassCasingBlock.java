package io.github.muxue1230.mi.machines.module;

import io.github.muxue1230.mi.multiblock.block.CasingBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** 工业玻璃：相邻的同种玻璃之间不画面（同原版玻璃），避免拼成的玻璃墙里出现一层层内壁。 */
public class GlassCasingBlock extends CasingBlock {
    public GlassCasingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }

    @Override
    protected float getShadeBrightness(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return 1.0f;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return true;
    }
}
