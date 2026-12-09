package io.github.muxue1230.mi.logistics.pipe;

import io.github.muxue1230.mi.api.unit.Temperature;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 流体管道（主规格 5.2）：按材料分等级，决定耐温和流量。管道向六个方向连接管道与流体设备，
 * 不同等级的管道可以互连，网络的流量取最低一级、耐温按每格分别判定。
 * 超出耐温上限的管道烧穿（方块损毁），流体留在源头。
 */
public class PipeBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(4, 4, 4, 12, 12, 12);

    private final int maxTemperature;
    private final long mbPerSecond;
    private final double lossPerBlock;
    private final long maxPressure;

    /**
     * @param maxCelsius   耐温上限 °C
     * @param mbPerSecond  流量上限 mB/s
     * @param lossPerBlock 每格散热系数 W/K（内衬、保温管更小）
     * @param maxBar       耐压上限 bar（绝对压力）
     */
    public PipeBlock(Properties properties, double maxCelsius, long mbPerSecond, double lossPerBlock, double maxBar) {
        super(properties);
        this.maxPressure = io.github.muxue1230.mi.api.unit.Units.bar(maxBar);
        this.maxTemperature = Temperature.ofCelsius(maxCelsius);
        this.mbPerSecond = mbPerSecond;
        this.lossPerBlock = lossPerBlock;
    }

    public int maxTemperature() {
        return maxTemperature;
    }

    public long maxPressure() {
        return maxPressure;
    }

    public long mbPerSecond() {
        return mbPerSecond;
    }

    public double lossPerBlock() {
        return lossPerBlock;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel sl && !old.is(state.getBlock())) FluidNetworks.get(sl).invalidate(pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (level instanceof ServerLevel sl && !newState.is(state.getBlock())) FluidNetworks.get(sl).invalidate(pos);
        super.onRemove(state, level, pos, newState, moving);
    }
}
