package io.github.muxue1230.mi.logistics.port;

import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.multiblock.block.MiBlockStateProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.BiFunction;

/** 端口方块：类型 + 由方块变体固定的角色（进料口、出料口……）。 */
public class PortBlock extends Block implements EntityBlock, io.github.muxue1230.mi.api.multiblock.PortBlock {
    private final PortType type;
    private final PortRole role;
    private final BiFunction<BlockPos, BlockState, ? extends PortBlockEntity> factory;

    public PortBlock(Properties properties, PortType type, PortRole role,
                     BiFunction<BlockPos, BlockState, ? extends PortBlockEntity> factory) {
        super(properties);
        this.type = type;
        this.role = role;
        this.factory = factory;
        registerDefaultState(stateDefinition.any()
                .setValue(MiBlockStateProperties.FORMED, false)
                .setValue(MiBlockStateProperties.ACTIVE, false));
    }

    public PortRole role() {
        return role;
    }

    @Override
    public PortType portType(BlockState state) {
        return type;
    }

    @Override
    public Optional<PortRole> fixedRole(BlockState state) {
        return Optional.of(role);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MiBlockStateProperties.FORMED, MiBlockStateProperties.ACTIVE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof PortBlockEntity be) {
            player.displayClientMessage(be.describe(), false);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PortBlockEntity be) {
            be.onBroken();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    static Component formedText(boolean formed) {
        return Component.translatable(formed ? "mi.port.formed" : "mi.port.unformed");
    }
}
