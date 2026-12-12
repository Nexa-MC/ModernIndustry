package io.github.muxue1230.mi.machines.world;

import io.github.muxue1230.mi.machines.MiBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 遗留占位方块（主规格：删除内容时的重映射）：已删除的方块经重映射表（{@code mi_remap.json}）
 * 指到这里。方块实体原样保留旧数据，拆掉时把旧数据里能认出的物品全部掉出来，玩家的东西不会凭空消失。
 */
public class LegacyPlaceholderBlock extends Block implements EntityBlock {
    public LegacyPlaceholderBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlaceholderBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PlaceholderBlockEntity be) {
            player.displayClientMessage(Component.translatable("mi.legacy.placeholder", be.legacyId().isEmpty() ? "?" : be.legacyId(),
                    be.items(level.registryAccess()).size()), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PlaceholderBlockEntity be) {
            for (ItemStack s : be.items(level.registryAccess())) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    public static class PlaceholderBlockEntity extends BlockEntity {
        /** 旧方块实体的完整数据（不含位置）。 */
        private CompoundTag legacy = new CompoundTag();

        public PlaceholderBlockEntity(BlockPos pos, BlockState state) {
            super(MiBlocks.LEGACY_PLACEHOLDER_ENTITY.get(), pos, state);
        }

        public String legacyId() {
            return legacy.getString("id");
        }

        public void setLegacy(CompoundTag tag) {
            legacy = tag.copy();
            setChanged();
        }

        /** 从旧数据里找出所有物品：任意深度的 {id, count} 复合标签。 */
        public List<ItemStack> items(HolderLookup.Provider registries) {
            List<ItemStack> out = new ArrayList<>();
            collect(legacy, registries, out, 0);
            return out;
        }

        private static void collect(Tag tag, HolderLookup.Provider registries, List<ItemStack> out, int depth) {
            if (depth > 16) return;
            if (tag instanceof CompoundTag c) {
                if (c.contains("id", Tag.TAG_STRING) && (c.contains("count") || c.contains("Count")) && depth > 0) {
                    ItemStack s = ItemStack.parseOptional(registries, c);
                    if (!s.isEmpty()) {
                        out.add(s);
                        return;
                    }
                }
                for (String k : c.getAllKeys()) collect(c.get(k), registries, out, depth + 1);
            } else if (tag instanceof ListTag l) {
                for (Tag t : l) collect(t, registries, out, depth + 1);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.put("legacy", legacy);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            if (tag.contains("legacy")) {
                legacy = tag.getCompound("legacy");
            } else {
                // 由别的方块实体重映射而来：整份旧数据就是 legacy
                legacy = tag.copy();
                for (String k : List.of("x", "y", "z")) legacy.remove(k);
            }
        }
    }
}
