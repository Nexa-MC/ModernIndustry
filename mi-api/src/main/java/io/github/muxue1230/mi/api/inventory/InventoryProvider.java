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

    /**
     * 可写句柄，供两阶段预留的第二阶段取货。返回 null 表示这个来源只读（预留仍可用，只是不能经 commit 取货）。
     * 只有 {@link #view} 对该位置返回非 null 的来源才会被问到。
     */
    default @Nullable InventoryHandle handle(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        return null;
    }
}
