package io.github.muxue1230.mi.api.storage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;

/**
 * 存储条件：某种物品能否存放在某个库房环境里（如「冷冻品要求 ≤ −18 °C」「危险品要求防爆库」）。
 * 任何模组都能注册（Chemistry 的危险品、Food 的冷链）；判断由 MI: Storage 在入库时调用。
 */
@ApiStatus.Experimental
public interface StorageCondition {
    ResourceLocation id();

    /** 这个条件管不管这件物品。 */
    boolean appliesTo(ItemStack stack);

    /** 环境是否满足。 */
    boolean test(StorageEnvironment environment, ItemStack stack);
}
