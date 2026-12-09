package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 创造模式能源：向相邻的同介质能源口无限供能（电动机 120 rpm / LV 电）。只用于创造模式、调试和测试；
 * 生存模式的能源来自锅炉 → 汽轮机 → 发电机（后续里程碑）。
 */
public class CreativeSourceBlock extends Block implements EntityBlock {
    private final EnergyMedium medium;
    private final double rpm;

    public CreativeSourceBlock(Properties properties, EnergyMedium medium, double rpm) {
        super(properties);
        this.medium = medium;
        this.rpm = rpm;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeSourceBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (!(l instanceof net.minecraft.server.level.ServerLevel sl) || !(be instanceof CreativeSourceBlockEntity src)) return;
            EnergyEndpoints.feedAdjacent(sl, pos, src);
            LineNetworks.get(sl).pump(pos, medium);
        };
    }

    /** 无限能源：每个求解周期最多送出 1 MJ（电）或 100 kJ（机械）。 */
    public static class CreativeSourceBlockEntity extends BlockEntity implements EnergyEndpoint {
        public CreativeSourceBlockEntity(BlockPos pos, BlockState state) {
            super(io.github.muxue1230.mi.machines.MiPower.CREATIVE_SOURCE_BLOCK_ENTITY.get(), pos, state);
        }

        private CreativeSourceBlock block() {
            return (CreativeSourceBlock) getBlockState().getBlock();
        }

        @Override public EnergyMedium medium() { return block().medium; }
        @Override public @Nullable io.github.muxue1230.mi.api.energy.VoltageTier tier() { return null; }
        @Override public boolean isProducer() { return true; }
        @Override public long available() { return medium().equals(EnergyMedium.MECHANICAL) ? 100_000 : 1_000_000; }
        @Override public long extract(long joules) { return Math.max(0, Math.min(joules, available())); }
        @Override public double rpm() { return block().rpm; }
        @Override public long demand() { return 0; }
        @Override public long accept(long joules, double rpm) { return 0; }
    }
}
