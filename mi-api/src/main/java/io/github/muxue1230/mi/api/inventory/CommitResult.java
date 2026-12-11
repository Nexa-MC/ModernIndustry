package io.github.muxue1230.mi.api.inventory;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/**
 * 两阶段预留第二阶段（{@link InventoryApi#commit}）的结果。
 *
 * @param items 取出的物品。{@link Status#COMMITTED} 时是全部预留物品；{@link Status#SHORTAGE} 时只会是回滚没能放回容器的部分
 *              （正常为空），调用方须妥善处理（例如掉落）
 */
@ApiStatus.Experimental
public record CommitResult(Status status, List<ItemStack> items) {
    public CommitResult {
        items = items.stream().map(ItemStack::copy).toList();
    }

    public enum Status {
        /** 已按预留数量全部取出，预留作废。 */
        COMMITTED,
        /** 预留不存在、已到期或已释放。 */
        NOT_FOUND,
        /** 库存被外部取走，扣掉其他预留后不够；什么也没取，预留保留到到期，调用方可重试或释放。 */
        SHORTAGE,
        /** 该位置的库存来源不支持取货。预留保留。 */
        UNSUPPORTED
    }

    public static CommitResult of(Status status) {
        return new CommitResult(status, List.of());
    }

    public boolean committed() {
        return status == Status.COMMITTED;
    }

    public long total() {
        long n = 0;
        for (ItemStack s : items) n += s.getCount();
        return n;
    }
}
