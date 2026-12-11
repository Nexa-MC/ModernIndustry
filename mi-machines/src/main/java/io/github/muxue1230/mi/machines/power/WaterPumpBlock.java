package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.energy.EnergyBuffer;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.port.FluidEndpoint;
import io.github.muxue1230.mi.logistics.pipe.FluidNetworks;
import io.github.muxue1230.mi.logistics.pipe.PipeBlock;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.machines.MiPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * 水泵（单方块）：贴着水源方块，吃 LV 电，额定 4 kW → 1000 mB/s 冷水（1 mB = 4 J），
 * 送进相邻的管道或流体进料口。不消耗水源方块。
 */
public class WaterPumpBlock extends Block implements EntityBlock {
    public static final long RATED_POWER = 4_000;
    public static final long JOULES_PER_MB = 4;
    public static final long MB_PER_TICK = RATED_POWER / 20 / JOULES_PER_MB;
    public static final long BUFFER = 1_000;

    public WaterPumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                   net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!level.isClientSide && io.github.muxue1230.mi.core.gui.GuiDevices.tryOpen(level, pos, player)) return net.minecraft.world.InteractionResult.CONSUME;
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PumpBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof PumpBlockEntity p) p.tick(sl);
        };
    }

    public static class PumpBlockEntity extends BlockEntity implements EnergyEndpoint, FluidEndpoint, io.github.muxue1230.mi.core.gui.GuiDevice {
        @Override
        public void writeGui(io.github.muxue1230.mi.core.gui.GuiWriter out) {
            out.fluid(net.minecraft.network.chat.Component.translatable("mi.gui.buffer"), net.minecraft.world.level.material.Fluids.WATER, water, BUFFER,
                    io.github.muxue1230.mi.api.unit.Temperature.AMBIENT, 0);
            out.bar(net.minecraft.network.chat.Component.translatable("mi.gui.electric"), (double) electric.stored() / electric.capacity(), 0xFFE8C43A,
                    net.minecraft.network.chat.Component.literal(electric.stored() + " / " + electric.capacity() + " J"));
        }

        private final EnergyBuffer electric = new EnergyBuffer(EnergyMedium.ELECTRIC, VoltageTier.LV, RATED_POWER, RATED_POWER, RATED_POWER);
        private long water;

        public PumpBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.PUMP_BLOCK_ENTITY.get(), pos, state);
        }

        // ---- 电 ----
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

        // ---- 水 ----
        @Override
        public TemperedFluid offer() {
            return water > 0 ? pumped(water) : TemperedFluid.EMPTY;
        }

        @Override
        public TemperedFluid take(long amount) {
            long n = Math.min(amount, water);
            water -= n;
            if (n > 0) setChanged();
            return n > 0 ? pumped(n) : TemperedFluid.EMPTY;
        }

        @Override
        public long receive(TemperedFluid fluid, boolean simulate) {
            return 0;
        }

        /** 泵出的水：扬程约 3 bar。 */
        private static TemperedFluid pumped(long amount) {
            return new TemperedFluid(Fluids.WATER, amount, Temperature.AMBIENT, io.github.muxue1230.mi.api.unit.Units.bar(3),
                    TemperedFluid.DEFAULT_PURITY);
        }

        public long water() {
            return water;
        }

        private boolean nextToWater(ServerLevel level) {
            for (Direction d : Direction.values()) {
                var fs = level.getFluidState(worldPosition.relative(d));
                if (fs.is(FluidTags.WATER) && fs.isSource()) return true;
            }
            return false;
        }

        void tick(ServerLevel level) {
            electric.resetTick();
            if (water < BUFFER && nextToWater(level)) {
                long mb = Math.min(Math.min(MB_PER_TICK, BUFFER - water), electric.stored() / JOULES_PER_MB);
                if (mb > 0) {
                    electric.extract(mb * JOULES_PER_MB, false);
                    water += mb;
                    setChanged();
                }
            }
            if (water <= 0) return;
            for (Direction d : Direction.values()) {
                if (water <= 0) break;
                BlockPos n = worldPosition.relative(d);
                if (level.getBlockEntity(n) instanceof FluidPortBlockEntity port) {
                    long got = port.fillExternal(pumped(water), false);
                    water -= got;
                } else if (level.getBlockState(n).getBlock() instanceof PipeBlock) {
                    FluidNetworks.get(level).activate(n);
                }
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            electric.save(tag);
            tag.putLong("water", water);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            electric.load(tag);
            water = tag.getLong("water");
        }
    }
}
