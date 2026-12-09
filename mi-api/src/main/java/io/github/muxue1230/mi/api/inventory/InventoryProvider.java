package io.github.muxue1230.mi.api.inventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/** 库存来源：能为某个位置给出快照就返回它，否则返回 null，交给下一个来源。 */
@ApiStatus.Experimental
@FunctionalInterface
public interface InventoryProvider {
    @Nullable InventoryView view(ServerLevel level, BlockPos pos, @Nullable Direction side);
}
