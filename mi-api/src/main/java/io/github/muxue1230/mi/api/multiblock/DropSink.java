package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * 控制器被破坏时接收结构内部库存（多方块框架 11.2 第 2 条）：
 * 物品全部掉落；流体留在世界，按每 1000 mB 一格在结构占地范围内放置流体方块，不足一格的余量损失。
 */
public interface DropSink {
    /** 立即在控制器处掉落。 */
    void item(ItemStack stack);

    /**
     * 排队掉落（仓储设计稿「拆除全掉、合并满堆、分 tick 生成」）：同种物品先合并成满堆，
     * 再按服务端配置每 tick 生成若干堆，避免一次拆除大库存生成成千上万个掉落物实体。
     * 默认直接回退到 {@link #item}。
     */
    @org.jetbrains.annotations.ApiStatus.Experimental
    default void itemQueued(ItemStack stack) {
        item(stack);
    }

    /**
     * @param amount      mB
     * @param temperature 0.1 K
     */
    void fluid(Fluid fluid, long amount, int temperature);
}
