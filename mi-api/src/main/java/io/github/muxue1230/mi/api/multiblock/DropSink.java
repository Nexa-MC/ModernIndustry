package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * 控制器被破坏时接收结构内部库存（多方块框架 11.2 第 2 条）：
 * 物品全部掉落；流体留在世界，按每 1000 mB 一格在结构占地范围内放置流体方块，不足一格的余量损失。
 */
public interface DropSink {
    void item(ItemStack stack);

    /**
     * @param amount      mB
     * @param temperature 0.1 K
     */
    void fluid(Fluid fluid, long amount, int temperature);
}
