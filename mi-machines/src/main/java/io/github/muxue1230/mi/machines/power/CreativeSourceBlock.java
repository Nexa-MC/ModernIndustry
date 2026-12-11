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

    /** 创造模式发电机：空手右键在通用 → 交流（构网）→ 直流之间切换（主规格 4.6，调试与测试用）。通用不给电网定类型。 */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                  net.minecraft.world.entity.player.Player player,
                                                                  net.minecraft.world.phys.BlockHitResult hit) {
        if (!medium.equals(EnergyMedium.ELECTRIC)) return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CreativeSourceBlockEntity src) {
            src.cycleCurrent();
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("mi.creative_generator.mode",
                    net.minecraft.network.chat.Component.translatable("mi.current." + src.currentType().getSerializedName())), true);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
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

        private io.github.muxue1230.mi.api.energy.CurrentType current = io.github.muxue1230.mi.api.energy.CurrentType.ANY;

        public void setCurrent(io.github.muxue1230.mi.api.energy.CurrentType current) {
            this.current = current;
            setChanged();
            if (level instanceof net.minecraft.server.level.ServerLevel sl) LineNetworks.get(sl).invalidate(worldPosition);
        }

        public void cycleCurrent() {
            var all = io.github.muxue1230.mi.api.energy.CurrentType.values();
            setCurrent(all[(current.ordinal() + 1) % all.length]);
        }

        @Override
        public io.github.muxue1230.mi.api.energy.CurrentType currentType() {
            if (!medium().equals(EnergyMedium.ELECTRIC)) return io.github.muxue1230.mi.api.energy.CurrentType.ANY;
            return current;
        }

        @Override
        protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putString("current", current.getSerializedName());
        }

        @Override
        protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            current = io.github.muxue1230.mi.api.energy.CurrentType.byName(tag.getString("current"), io.github.muxue1230.mi.api.energy.CurrentType.ANY);
        }
    }
}
