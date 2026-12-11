package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.energy.EnergyBuffer;
import io.github.muxue1230.mi.logistics.pipe.PipeBlock;
import io.github.muxue1230.mi.logistics.pipe.PipeHeater;
import io.github.muxue1230.mi.machines.MiPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 电伴热保温钢管：保温钢管外缠电热带，旁边接 LV 电缆，每格最多 100 W 补偿散热。
 * 管网求解时取走储存的电能；伴热只补偿散热，不会把流体加热到比源头更高（见 FluidNetworks）。
 */
public class HeatTracedPipeBlock extends PipeBlock implements EntityBlock {
    public static final long RATED_WATTS = 100;

    public HeatTracedPipeBlock(Properties properties) {
        super(properties, 600, 1000, 0.2, 64, false);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeaterBlockEntity(pos, state);
    }

    public static class HeaterBlockEntity extends BlockEntity implements EnergyEndpoint, PipeHeater {
        /** 存 1 秒的电。 */
        private final EnergyBuffer electric = new EnergyBuffer(EnergyMedium.ELECTRIC, VoltageTier.LV, RATED_WATTS * 20, RATED_WATTS * 20, RATED_WATTS * 20);

        public HeaterBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.HEAT_TRACED_PIPE_BLOCK_ENTITY.get(), pos, state);
        }

        @Override public EnergyMedium medium() { return EnergyMedium.ELECTRIC; }
        @Override public VoltageTier tier() { return VoltageTier.LV; }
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

        @Override
        public double drawHeat(int ticks) {
            if (ticks <= 0) return 0;
            electric.resetTick();
            long got = electric.extract(RATED_WATTS * ticks / 20, false);
            if (got > 0) setChanged();
            return got * 20.0 / ticks;
        }

        public long stored() {
            return electric.stored();
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putLong("energy", electric.stored());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            electric.insert(Math.min(tag.getLong("energy"), electric.capacity()), false);
        }
    }
}
