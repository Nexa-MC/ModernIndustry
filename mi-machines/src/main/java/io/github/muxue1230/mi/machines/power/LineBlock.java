package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 线路方块（主规格 4.3）：电缆向六个方向连接同型号电缆与能源设备；传动轴只沿自己的轴向连接。
 * 放置和破坏时让网络失效重建，运行时不扫描。
 */
public class LineBlock extends Block {
    private static final VoxelShape CABLE = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape SHAFT_X = Block.box(0, 6, 6, 16, 10, 10);
    private static final VoxelShape SHAFT_Y = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape SHAFT_Z = Block.box(6, 6, 0, 10, 10, 16);

    private final EnergyMedium medium;
    private final @Nullable VoltageTier tier;
    /** 每格电阻 Ω（电缆）。 */
    private final double ohmPerBlock;

    public LineBlock(Properties properties, EnergyMedium medium, @Nullable VoltageTier tier, double ohmPerBlock) {
        super(properties);
        this.medium = medium;
        this.tier = tier;
        this.ohmPerBlock = ohmPerBlock;
        if (isShaft()) registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
    }

    public boolean isShaft() {
        return medium.equals(EnergyMedium.MECHANICAL);
    }

    public EnergyMedium medium() {
        return medium;
    }

    public @Nullable VoltageTier tier() {
        return tier;
    }

    public double ohmPerBlock() {
        return ohmPerBlock;
    }

    /** 这格线路向 side 方向是否连通。 */
    public boolean connects(BlockState state, Direction side) {
        return !isShaft() || side.getAxis() == state.getValue(BlockStateProperties.AXIS);
    }

    /** 两格线路能否连成同一网络。 */
    public boolean sameLine(LineBlock other) {
        return other.medium.equals(medium) && other.tier == tier;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        // 构造时字段还没赋值：两种线路都带 axis 属性，电缆不使用它
        builder.add(BlockStateProperties.AXIS);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(BlockStateProperties.AXIS, ctx.getClickedFace().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return RotatedPillarBlock.rotatePillar(state, rotation);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!isShaft()) return CABLE;
        return switch (state.getValue(BlockStateProperties.AXIS)) {
            case X -> SHAFT_X;
            case Y -> SHAFT_Y;
            case Z -> SHAFT_Z;
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel sl && !old.is(state.getBlock())) LineNetworks.get(sl).invalidate(pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (level instanceof ServerLevel sl && !newState.is(state.getBlock())) LineNetworks.get(sl).invalidate(pos);
        super.onRemove(state, level, pos, newState, moving);
    }
}
