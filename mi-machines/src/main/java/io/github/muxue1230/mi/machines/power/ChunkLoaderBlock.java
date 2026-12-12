package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.energy.EnergyBuffer;
import io.github.muxue1230.mi.machines.MiPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 工业区块加载器（主规格 3.5）：吃 LV 电，额定 2 kW，通电时让周围 3×3 区块常驻。
 * 断电 2 秒后释放。几台加载器覆盖同一区块时按引用计数，最后一台释放时才真正解除常驻。
 */
public class ChunkLoaderBlock extends Block implements EntityBlock {
    public static final long RATED_POWER = 2_000;
    public static final long PER_TICK = RATED_POWER / 20;
    public static final int RADIUS = 1;
    static final int GRACE_TICKS = 40;

    /** 维度 → 区块 → 正在加载它的加载器位置。 */
    private static final Map<ResourceKey<Level>, Map<Long, Set<BlockPos>>> HOLDERS = new HashMap<>();

    public ChunkLoaderBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.POWERED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LoaderBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof LoaderBlockEntity b) b.tick(sl);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LoaderBlockEntity be) {
            player.displayClientMessage(Component.translatable(be.loading ? "mi.chunk_loader.on" : "mi.chunk_loader.off",
                    2 * RADIUS + 1, 2 * RADIUS + 1), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (level instanceof ServerLevel sl && !state.is(newState.getBlock())) release(sl, pos);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** 当前被加载器常驻的区块数（测试与诊断用）。 */
    public static int heldChunks(ServerLevel level) {
        return HOLDERS.getOrDefault(level.dimension(), Map.of()).size();
    }

    public static boolean holds(ServerLevel level, ChunkPos chunk) {
        return HOLDERS.getOrDefault(level.dimension(), Map.of()).containsKey(chunk.toLong());
    }

    static void hold(ServerLevel level, BlockPos loader) {
        Map<Long, Set<BlockPos>> map = HOLDERS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        ChunkPos c = new ChunkPos(loader);
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                long key = ChunkPos.asLong(c.x + dx, c.z + dz);
                Set<BlockPos> set = map.computeIfAbsent(key, k -> new HashSet<>());
                if (set.isEmpty()) level.setChunkForced(c.x + dx, c.z + dz, true);
                set.add(loader.immutable());
            }
        }
    }

    static void release(ServerLevel level, BlockPos loader) {
        Map<Long, Set<BlockPos>> map = HOLDERS.get(level.dimension());
        ChunkPos c = new ChunkPos(loader);
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                long key = ChunkPos.asLong(c.x + dx, c.z + dz);
                Set<BlockPos> set = map == null ? null : map.get(key);
                if (set != null) {
                    set.remove(loader);
                    if (!set.isEmpty()) continue;
                    map.remove(key);
                }
                // 没有别的加载器在用（或重启后表里没有记录）：解除常驻
                level.setChunkForced(c.x + dx, c.z + dz, false);
            }
        }
    }

    public static class LoaderBlockEntity extends BlockEntity implements EnergyEndpoint {
        private final EnergyBuffer electric = new EnergyBuffer(EnergyMedium.ELECTRIC, VoltageTier.LV, RATED_POWER, RATED_POWER, RATED_POWER);
        private boolean loading;
        private int starved;

        public LoaderBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.CHUNK_LOADER_BLOCK_ENTITY.get(), pos, state);
        }

        public boolean loading() {
            return loading;
        }

        @Override public EnergyMedium medium() { return EnergyMedium.ELECTRIC; }
        @Override public VoltageTier tier() { return VoltageTier.LV; }
        @Override public io.github.muxue1230.mi.api.energy.CurrentType currentType() { return io.github.muxue1230.mi.api.energy.CurrentType.AC; }
        @Override public boolean isProducer() { return false; }
        @Override public long available() { return 0; }
        @Override public long extract(long joules) { return 0; }
        @Override public long demand() { return electric.capacity() - electric.stored(); }

        @Override
        public long accept(long joules, double rpm) {
            electric.resetTick();
            long n = electric.insert(joules, false);
            if (n > 0) setChanged();
            return n;
        }

        @Override
        public void overvoltage() {
            if (level instanceof ServerLevel sl) sl.destroyBlock(worldPosition, false);
        }

        void tick(ServerLevel level) {
            electric.resetTick();
            boolean fed = electric.stored() >= PER_TICK;
            if (fed) {
                electric.extract(PER_TICK, false);
                starved = 0;
            } else {
                starved++;
            }
            boolean want = fed || (loading && starved < GRACE_TICKS);
            if (want && !loading) {
                hold(level, worldPosition);
                loading = true;
                setChanged();
            } else if (!want && loading) {
                release(level, worldPosition);
                loading = false;
                setChanged();
            } else if (loading && !HOLDERS.getOrDefault(level.dimension(), Map.of()).containsKey(new ChunkPos(worldPosition).toLong())) {
                hold(level, worldPosition); // 重启后重新登记
            }
            BlockState s = getBlockState();
            if (s.getValue(BlockStateProperties.POWERED) != loading) level.setBlock(worldPosition, s.setValue(BlockStateProperties.POWERED, loading), 3);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            electric.save(tag);
            tag.putBoolean("loading", loading);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            electric.load(tag);
            loading = tag.getBoolean("loading");
        }
    }
}
