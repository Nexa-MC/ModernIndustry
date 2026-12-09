package io.github.muxue1230.mi.api.port;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.util.function.Predicate;

/**
 * 物品端口契约（多方块框架 6.1）：机械臂、传送带、衍生模组的物流设备通过它与端口交换物品。
 * 只有已成型的进料口接受 {@link #insert}，只有已成型的出料口允许 {@link #extract}；都受端口限速约束。
 */
@ApiStatus.Experimental
public interface ItemEndpoint {
    /** 外部放入。@return 没能放进去的剩余部分 */
    ItemStack insert(ItemStack stack, boolean simulate);

    /** 外部取出至多 amount 个符合 filter 的物品。 */
    ItemStack extract(Predicate<ItemStack> filter, int amount, boolean simulate);

    /** 端口里符合 filter 的物品数量（只读，不受限速约束）。 */
    int count(Predicate<ItemStack> filter);
}
