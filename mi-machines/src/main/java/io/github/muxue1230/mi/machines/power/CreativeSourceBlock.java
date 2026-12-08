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
            for (Direction d : Direction.values()) {
                if (l.getBlockEntity(pos.relative(d)) instanceof EnergyPortBlockEntity port && port.medium().equals(medium)) {
                    port.supply(port.buffer().capacity(), rpm);
                }
            }
        };
    }

    public static class CreativeSourceBlockEntity extends BlockEntity {
        public CreativeSourceBlockEntity(BlockPos pos, BlockState state) {
            super(io.github.muxue1230.mi.machines.MiPower.CREATIVE_SOURCE_BLOCK_ENTITY.get(), pos, state);
        }
    }
}
