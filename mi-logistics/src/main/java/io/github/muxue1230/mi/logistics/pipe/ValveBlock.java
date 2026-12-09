package io.github.muxue1230.mi.logistics.pipe;

import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.port.FluidEndpoint;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.multiblock.MiMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 阀门（主规格 5.2、5.4 执行器）：把两段管网隔开，背面（输入）的流体按开度流向正面（输出）。
 * 额定流量 1000 mB/s × 开度；手持扳手右键切换开度 100% → 75% → 50% → 25% → 0%；有红石信号时关闭。
 * 开度以后由 PLC 写入。
 */
public class ValveBlock extends Block implements EntityBlock {
    public static final int[] OPENINGS = {100, 75, 50, 25, 0};
    public static final long RATED_MB_PER_SECOND = 1000;
    public static final long BUFFER = 250;

    public ValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, ctx.getNearestLookingDirection());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ValveBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof ValveBlockEntity v) v.tick(sl);
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(MiMultiblock.WRENCH.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ValveBlockEntity v) {
            v.cycle();
            player.displayClientMessage(Component.translatable("mi.valve.opening", v.opening() + "%"), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ValveBlockEntity v) {
            int effective = v.effectiveOpening(level);
            player.displayClientMessage(Component.translatable(getDescriptionId()).append(String.format(Locale.ROOT,
                    ": %d%%%s, %d mB", v.opening(), effective == 0 && v.opening() > 0 ? " (redstone)" : "", v.buffer.amount())), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static class ValveBlockEntity extends BlockEntity implements FluidEndpoint.Sided {
        private TemperedFluid buffer = TemperedFluid.EMPTY;
        private int openingIndex;
        private long lastTick = -1;
        private long passedThisTick;

        private final FluidEndpoint in = new FluidEndpoint() {
            @Override public TemperedFluid offer() { return TemperedFluid.EMPTY; }
            @Override public TemperedFluid take(long amount) { return TemperedFluid.EMPTY; }
            @Override public long receive(TemperedFluid fluid, boolean simulate) {
                if (level == null || fluid.isEmpty()) return 0;
                if (!buffer.isEmpty() && buffer.fluid() != fluid.fluid()) return 0;
                long now = level.getGameTime();
                if (now != lastTick) {
                    lastTick = now;
                    passedThisTick = 0;
                }
                // 管网每 5 tick 求解一次：每次最多放行 5 tick 的量
                long cap = RATED_MB_PER_SECOND * effectiveOpening(level) / 100 * FluidNetworks.SOLVE_INTERVAL / 20 - passedThisTick;
                long n = Math.max(0, Math.min(Math.min(fluid.amount(), BUFFER - buffer.amount()), cap));
                if (n > 0 && !simulate) {
                    buffer = buffer.mix(fluid.withAmount(n));
                    passedThisTick += n;
                    setChanged();
                }
                return n;
            }
        };

        private final FluidEndpoint out = new FluidEndpoint() {
            @Override public TemperedFluid offer() { return buffer; }
            @Override public TemperedFluid take(long amount) {
                long n = Math.min(amount, buffer.amount());
                TemperedFluid got = buffer.withAmount(n);
                buffer = buffer.withAmount(buffer.amount() - n);
                if (n > 0) setChanged();
                return got;
            }
            @Override public long receive(TemperedFluid fluid, boolean simulate) { return 0; }
        };

        public ValveBlockEntity(BlockPos pos, BlockState state) {
            super(MiLogistics.VALVE_BLOCK_ENTITY.get(), pos, state);
        }

        private Direction facing() {
            return getBlockState().getValue(BlockStateProperties.FACING);
        }

        @Override
        public @Nullable FluidEndpoint endpoint(Direction side) {
            if (side == facing()) return out;
            if (side == facing().getOpposite()) return in;
            return null;
        }

        public int opening() {
            return OPENINGS[openingIndex];
        }

        public void setOpening(int percent) {
            for (int i = 0; i < OPENINGS.length; i++) if (OPENINGS[i] == percent) openingIndex = i;
            setChanged();
        }

        /** 实际开度：有红石信号时为 0。 */
        public int effectiveOpening(Level level) {
            return level.hasNeighborSignal(worldPosition) ? 0 : opening();
        }

        public TemperedFluid buffer() {
            return buffer;
        }

        void cycle() {
            openingIndex = (openingIndex + 1) % OPENINGS.length;
            setChanged();
        }

        void tick(ServerLevel level) {
            if (buffer.isEmpty()) return;
            BlockPos front = worldPosition.relative(facing());
            if (level.getBlockState(front).getBlock() instanceof PipeBlock) FluidNetworks.get(level).activate(front);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putInt("opening", openingIndex);
            if (!buffer.isEmpty()) TemperedFluid.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, buffer)
                    .result().ifPresent(t -> tag.put("buffer", t));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            openingIndex = Math.floorMod(tag.getInt("opening"), OPENINGS.length);
            buffer = tag.contains("buffer") ? TemperedFluid.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("buffer"))
                    .result().orElse(TemperedFluid.EMPTY) : TemperedFluid.EMPTY;
        }
    }
}
