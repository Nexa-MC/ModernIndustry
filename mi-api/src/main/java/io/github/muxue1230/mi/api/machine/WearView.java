package io.github.muxue1230.mi.api.machine;

import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/**
 * 耗损部件的只读视图（MVP 设施规格「磨损」）：正常工况每完成一次工艺耗 1 点（按时计的部件每运行 tick 耗 1 点），
 * 异常工况按超限倍数加速（上限 10 倍），耗尽则停机，更换后恢复。
 */
@ApiStatus.Experimental
public interface WearView {
    /** 部件名，如 jaw_plate、lining、electrodes。 */
    String name();

    /** 总寿命点数。 */
    long capacity();

    /** 已耗损点数（向下取整）。 */
    long damage();

    default boolean isWornOut() {
        return damage() >= capacity();
    }

    /** 剩余比例 0–1。 */
    default double remaining() {
        return capacity() <= 0 ? 0 : Math.max(0, 1 - damage() / (double) capacity());
    }

    /** 结构逻辑若有耗损部件，实现它供 PLC、看板与衍生模组读取。 */
    interface Provider {
        List<? extends WearView> wearParts();
    }
}
