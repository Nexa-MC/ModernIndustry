package io.github.muxue1230.mi.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/**
 * 图样空间 → 世界空间的变换（4 个水平朝向 × 是否镜像，共 8 种）。
 * <p>
 * 图样约定：层 = Y（从下到上），行 = Z（第 0 行是控制器所在的正面，向结构内部递增），字符 = X（站在正面看，从左到右）。
 * 以控制器朝北为基准写图样：X+ = 西，Z+ = 南。{@code facing} 是控制器正面朝向。
 */
public record Transform(Direction facing, boolean mirror) {
    public Transform {
        if (facing.getAxis().isVertical()) throw new IllegalArgumentException("控制器朝向必须是水平方向");
    }

    public BlockPos apply(BlockPos origin, int dx, int dy, int dz) {
        Direction right = mirror ? facing.getClockWise() : facing.getCounterClockWise();
        Direction depth = facing.getOpposite();
        return new BlockPos(
                origin.getX() + right.getStepX() * dx + depth.getStepX() * dz,
                origin.getY() + dy,
                origin.getZ() + right.getStepZ() * dx + depth.getStepZ() * dz);
    }

    public long applyLong(BlockPos origin, int dx, int dy, int dz) {
        return apply(origin, dx, dy, dz).asLong();
    }

    /** 图样里写的方向（以控制器朝北为基准）→ 世界方向。 */
    public Direction rotateDirection(Direction patternDirection) {
        if (patternDirection.getAxis().isVertical()) return patternDirection;
        Direction d = mirror ? Mirror.FRONT_BACK.mirror(patternDirection) : patternDirection;
        return rotation().rotate(d);
    }

    public Rotation rotation() {
        return switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }
}
