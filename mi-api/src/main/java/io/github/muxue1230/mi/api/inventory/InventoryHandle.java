package io.github.muxue1230.mi.api.inventory;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.util.function.Predicate;

/**
 * 可写的库存句柄：两阶段预留的第二阶段用它真正取货，失败时把已取出的放回去。
 * 只在服务端主线程、同一 tick 内使用，不要缓存。
 */
@ApiStatus.Experimental
public interface InventoryHandle {
    /** 取出第一种符合 filter 的物品，最多 max 个。@return 取出的物品（没有则为空） */
    ItemStack extract(Predicate<ItemStack> filter, int max, boolean simulate);

    /** 放回物品（回滚用）。@return 放不进去的剩余部分 */
    ItemStack insert(ItemStack stack, boolean simulate);
}
