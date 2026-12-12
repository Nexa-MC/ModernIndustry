package io.github.muxue1230.mi.machines.effect;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * 单方块设备的「运行中」外观（方块状态 powered）：最近 1 秒内干过活就算运行，
 * 每 10 tick 最多改一次方块状态，只通知客户端，不触发邻居更新。
 */
public final class RunIndicator {
    private long lastActive = Long.MIN_VALUE / 2;

    public void mark(ServerLevel level) {
        lastActive = level.getGameTime();
    }

    public void update(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (now % 10 != 0) return;
        boolean on = now - lastActive <= 20;
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(BlockStateProperties.POWERED) && s.getValue(BlockStateProperties.POWERED) != on) {
            level.setBlock(pos, s.setValue(BlockStateProperties.POWERED, on), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
