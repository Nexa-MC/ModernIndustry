package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.CurrentType;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.energy.EnergyBuffer;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.multiblock.Transform;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.blueprint.BlueprintPlan;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 自动建造机（框架规格 7.2）：贴着控制器放，从贴着的箱子等容器里取方块，按施工图自下而上补齐缺的格子。
 * 吃 LV 电，每放一块 1 kJ，每 5 tick 放一块。只往空气里放，不拆放错的方块。
 */
public class AutoBuilderBlock extends Block implements EntityBlock {
    public static final long PER_BLOCK = 1_000;
    public static final int INTERVAL = 5;

    public AutoBuilderBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BuilderBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof BuilderBlockEntity b && l.getGameTime() % INTERVAL == 0) b.tick(sl);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BuilderBlockEntity be) {
            player.displayClientMessage(Component.translatable("mi.auto_builder.status." + be.status, be.placed), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static class BuilderBlockEntity extends BlockEntity implements EnergyEndpoint {
        private final EnergyBuffer electric = new EnergyBuffer(EnergyMedium.ELECTRIC, VoltageTier.LV, 4 * PER_BLOCK, 4 * PER_BLOCK, 4 * PER_BLOCK);
        /** idle / no_controller / no_power / no_material / done / building */
        private String status = "idle";
        private int placed;

        public BuilderBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.AUTO_BUILDER_BLOCK_ENTITY.get(), pos, state);
        }

        public int placed() {
            return placed;
        }

        public String status() {
            return status;
        }

        @Override public EnergyMedium medium() { return EnergyMedium.ELECTRIC; }
        @Override public VoltageTier tier() { return VoltageTier.LV; }
        @Override public CurrentType currentType() { return CurrentType.AC; }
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
            ControllerBlockEntity ctrl = null;
            for (Direction d : Direction.values()) {
                if (level.getBlockEntity(worldPosition.relative(d)) instanceof ControllerBlockEntity c) {
                    ctrl = c;
                    break;
                }
            }
            if (ctrl == null) {
                status = "no_controller";
                return;
            }
            StructureDefinition def = BlueprintPlan.definitionFor(ctrl).orElse(null);
            if (def == null) {
                status = "no_controller";
                return;
            }
            Transform t = new Transform(ctrl.facing(), false);
            List<BlueprintPlan.Planned> plan = BlueprintPlan.plan(level, ctrl, def);
            boolean missing = false;
            for (BlueprintPlan.Planned c : plan) {
                if (c.ok() || c.suggestion() == null || !level.getBlockState(c.pos()).canBeReplaced()) continue;
                missing = true;
                electric.resetTick();
                if (electric.stored() < PER_BLOCK) {
                    status = "no_power";
                    return;
                }
                BlockState place = take(level, c, t);
                if (place == null) continue; // 这种方块没有，先放别的
                level.setBlock(c.pos(), place, 3);
                level.playSound(null, c.pos(), place.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.6f, 1f);
                electric.extract(PER_BLOCK, false);
                placed++;
                status = "building";
                setChanged();
                return;
            }
            status = missing ? "no_material" : "done";
        }

        /** 从贴着的容器里取一个能放进这格的方块。 */
        private @Nullable BlockState take(ServerLevel level, BlueprintPlan.Planned cell, Transform t) {
            for (Direction d : Direction.values()) {
                Container c = HopperBlockEntity.getContainerAt(level, worldPosition.relative(d));
                if (c == null) continue;
                for (int i = 0; i < c.getContainerSize(); i++) {
                    ItemStack s = c.getItem(i);
                    if (!(s.getItem() instanceof BlockItem bi)) continue;
                    BlockState state = BlueprintPlan.placeable(cell.matcher(), bi.getBlock(), t);
                    if (state == null) continue;
                    c.removeItem(i, 1);
                    c.setChanged();
                    return state;
                }
            }
            return null;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            electric.save(tag);
            tag.putInt("placed", placed);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            electric.load(tag);
            placed = tag.getInt("placed");
        }
    }
}
