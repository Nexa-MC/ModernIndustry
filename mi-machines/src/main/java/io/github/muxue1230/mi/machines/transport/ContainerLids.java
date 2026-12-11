package io.github.muxue1230.mi.machines.transport;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 机械臂伸进箱子时开盖、搬完合盖：箱子、陷阱箱、潜影盒走方块事件，木桶切 open 状态。 */
public final class ContainerLids {
    private ContainerLids() {}

    /** @return 这一格是否有盖子可开（之后要调 {@link #close}） */
    public static boolean open(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof ShulkerBoxBlock) {
            level.blockEvent(pos, s.getBlock(), 1, Math.max(1, openers(level, pos, s) + 1));
            level.playSound(null, pos, s.getBlock() instanceof ChestBlock ? SoundEvents.CHEST_OPEN : SoundEvents.SHULKER_BOX_OPEN,
                    SoundSource.BLOCKS, 0.4f, level.random.nextFloat() * 0.1f + 0.9f);
            return true;
        }
        if (s.getBlock() instanceof BarrelBlock && s.hasProperty(BarrelBlock.OPEN)) {
            if (!s.getValue(BarrelBlock.OPEN)) {
                level.setBlock(pos, s.setValue(BarrelBlock.OPEN, true), 3);
                level.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.4f, level.random.nextFloat() * 0.1f + 0.9f);
            }
            return true;
        }
        return false;
    }

    /** 合盖；还有玩家开着时保持他们看到的打开状态。 */
    public static void close(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        int players = openers(level, pos, s);
        if (s.getBlock() instanceof ChestBlock || s.getBlock() instanceof ShulkerBoxBlock) {
            level.blockEvent(pos, s.getBlock(), 1, players);
            if (players == 0) {
                level.playSound(null, pos, s.getBlock() instanceof ChestBlock ? SoundEvents.CHEST_CLOSE : SoundEvents.SHULKER_BOX_CLOSE,
                        SoundSource.BLOCKS, 0.4f, level.random.nextFloat() * 0.1f + 0.9f);
            }
        } else if (s.getBlock() instanceof BarrelBlock && s.hasProperty(BarrelBlock.OPEN) && s.getValue(BarrelBlock.OPEN) && players == 0) {
            level.setBlock(pos, s.setValue(BarrelBlock.OPEN, false), 3);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4f, level.random.nextFloat() * 0.1f + 0.9f);
        }
    }

    private static int openers(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof ChestBlock) return ChestBlockEntity.getOpenCount(level, pos);
        // 木桶、潜影盒：看有没有玩家正开着这个容器
        int n = 0;
        for (var p : level.players()) {
            if (p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu m && m.getContainer() == level.getBlockEntity(pos)) n++;
            else if (p.containerMenu instanceof net.minecraft.world.inventory.ShulkerBoxMenu && p.distanceToSqr(pos.getCenter()) < 64
                    && s.getBlock() instanceof ShulkerBoxBlock) n++;
        }
        return n;
    }
}
