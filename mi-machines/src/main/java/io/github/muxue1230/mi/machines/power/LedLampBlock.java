package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.energy.EnergyBuffer;
import io.github.muxue1230.mi.machines.MiPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * 工业 LED 灯（规格 4.4 荧石 = 稀土荧光粉）：接 LV 电，额定 100 W（现实里一盏工矿 LED 灯 100–200 W，
 * 顶替 400 W 的金卤灯），有电时亮度 15，断电半秒后熄灭。
 */
public class LedLampBlock extends Block implements EntityBlock {
    public static final long RATED_POWER = 100;
    public static final long PER_TICK = RATED_POWER / 20;
    static final int GRACE_TICKS = 10;

    public LedLampBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0));
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LampBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof LampBlockEntity b) b.tick(sl);
        };
    }

    public static class LampBlockEntity extends BlockEntity implements EnergyEndpoint {
        private final EnergyBuffer electric = new EnergyBuffer(EnergyMedium.ELECTRIC, VoltageTier.LV, RATED_POWER, RATED_POWER, RATED_POWER);
        private int starved = GRACE_TICKS;

        public LampBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.LED_LAMP_BLOCK_ENTITY.get(), pos, state);
        }

        public boolean lit() {
            return getBlockState().getValue(BlockStateProperties.LIT);
        }

        @Override public EnergyMedium medium() { return EnergyMedium.ELECTRIC; }
        @Override public VoltageTier tier() { return VoltageTier.LV; }
        @Override public io.github.muxue1230.mi.api.energy.CurrentType currentType() { return io.github.muxue1230.mi.api.energy.CurrentType.ANY; } // LED 驱动电源交直流通用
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
            if (electric.stored() >= PER_TICK) {
                electric.extract(PER_TICK, false);
                starved = 0;
            } else if (starved < GRACE_TICKS) {
                starved++;
            }
            boolean on = starved < GRACE_TICKS;
            BlockState s = getBlockState();
            if (s.getValue(BlockStateProperties.LIT) != on) level.setBlock(worldPosition, s.setValue(BlockStateProperties.LIT, on), 3);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            electric.save(tag);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            electric.load(tag);
        }
    }
}
