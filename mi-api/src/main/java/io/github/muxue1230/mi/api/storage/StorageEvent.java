package io.github.muxue1230.mi.api.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

/** 入出库事件：MI: Storage 发出，其他模组（遥测、成就、PLC 报警）监听。 */
@ApiStatus.Experimental
public record StorageEvent(Kind kind, ServerLevel level, BlockPos warehouse, ItemStack stack) {
    public enum Kind { STORE, RETRIEVE }

    @FunctionalInterface
    public interface Listener {
        void on(StorageEvent event);
    }
}
