package io.github.muxue1230.mi.neoforge.compat.create;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.muxue1230.mi.core.gui.GuiDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 动力耦合器：正面接 Create 的传动杆，背面接现代工业的传动轴。界面里切换方向。
 * 放置时正面朝向玩家看过去的方向的反面（和 Create 的定向方块一致），所以对着 Create 的轴放就行。
 */
public class PowerCouplerBlock extends DirectionalKineticBlock implements IBE<PowerCouplerBlockEntity> {
    public PowerCouplerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && GuiDevices.tryOpen(level, pos, player)) return InteractionResult.CONSUME;
        return InteractionResult.SUCCESS;
    }

    @Override
    public Class<PowerCouplerBlockEntity> getBlockEntityClass() {
        return PowerCouplerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PowerCouplerBlockEntity> getBlockEntityType() {
        return CreateCompat.POWER_COUPLER_BLOCK_ENTITY.get();
    }
}
