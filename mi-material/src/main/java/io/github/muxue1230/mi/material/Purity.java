package io.github.muxue1230.mi.material;

import io.github.muxue1230.mi.api.material.PurityGrade;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import net.minecraft.world.item.ItemStack;

/** 物品纯度读写。没有纯度组件的物品视为粗制。 */
public final class Purity {
    private Purity() {}

    public static PurityGrade get(ItemStack stack) {
        PurityGrade grade = stack.get(MiDataComponents.PURITY.get());
        return grade != null ? grade : PurityGrade.CRUDE;
    }

    /** 设置纯度；粗制等同于无组件，以保证与未标注的同种物品可以堆叠。 */
    public static ItemStack set(ItemStack stack, PurityGrade grade) {
        if (grade == PurityGrade.CRUDE) {
            stack.remove(MiDataComponents.PURITY.get());
        } else {
            stack.set(MiDataComponents.PURITY.get(), grade);
        }
        return stack;
    }
}
