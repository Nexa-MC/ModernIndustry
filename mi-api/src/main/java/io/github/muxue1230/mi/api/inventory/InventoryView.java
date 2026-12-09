package io.github.muxue1230.mi.api.inventory;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.util.function.Predicate;

/**
 * 一个库存的只读快照（主规格 5.1「库存读取接口」）：主线程取得、只在当前 tick 内有效。
 * 来源可以是原版容器、其他模组的物品能力，或 MI: Storage 的库位库（经 {@link InventoryApi#registerProvider} 注册）。
 * {@link #get} 返回副本，修改它不影响库存本身。
 */
@ApiStatus.Experimental
public interface InventoryView {
    InventoryView EMPTY = new InventoryView() {
        @Override public int slots() { return 0; }
        @Override public ItemStack get(int slot) { return ItemStack.EMPTY; }
    };

    /** 槽位数（或库位数）。PLC 按「扫描的槽位数 ÷ 64，向上取整」计费。 */
    int slots();

    /** 槽位内容的副本。 */
    ItemStack get(int slot);

    /** 符合 filter 的物品总数。 */
    default long count(Predicate<ItemStack> filter) {
        long n = 0;
        for (int i = 0; i < slots(); i++) {
            ItemStack s = get(i);
            if (!s.isEmpty() && filter.test(s)) n += s.getCount();
        }
        return n;
    }
}
