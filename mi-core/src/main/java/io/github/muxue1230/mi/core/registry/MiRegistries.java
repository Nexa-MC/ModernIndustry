package io.github.muxue1230.mi.core.registry;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.Registrar;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** MI Core 命名空间 {@code mi} 的全部注册器。各模块在自己的 init 中往这里登记条目。 */
public final class MiRegistries {
    public static final Registrar<Block> BLOCKS = registrar(Registries.BLOCK);
    public static final Registrar<Item> ITEMS = registrar(Registries.ITEM);
    public static final Registrar<BlockEntityType<?>> BLOCK_ENTITIES = registrar(Registries.BLOCK_ENTITY_TYPE);
    public static final Registrar<DataComponentType<?>> DATA_COMPONENTS = registrar(Registries.DATA_COMPONENT_TYPE);
    public static final Registrar<RecipeType<?>> RECIPE_TYPES = registrar(Registries.RECIPE_TYPE);
    public static final Registrar<RecipeSerializer<?>> RECIPE_SERIALIZERS = registrar(Registries.RECIPE_SERIALIZER);
    public static final Registrar<CreativeModeTab> CREATIVE_TABS = registrar(Registries.CREATIVE_MODE_TAB);
    public static final Registrar<net.minecraft.advancements.CriterionTrigger<?>> TRIGGERS = registrar(Registries.TRIGGER_TYPE);

    /** 创造模式物品栏内容：按登记顺序显示。 */
    private static final List<Supplier<? extends Item>> TAB_CONTENTS = new ArrayList<>();

    public static final RegistryRef<CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main", () ->
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.mi.main"))
                    .icon(() -> new ItemStack(TAB_CONTENTS.isEmpty() ? Items.IRON_INGOT : TAB_CONTENTS.getFirst().get()))
                    .displayItems((params, output) -> TAB_CONTENTS.forEach(s -> output.accept(s.get())))
                    .build());

    private MiRegistries() {}

    private static <T> Registrar<T> registrar(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> key) {
        return MiPlatform.get().registrar(key, MiConstants.MOD_ID);
    }

    public static void addToCreativeTab(Supplier<? extends Item> item) {
        TAB_CONTENTS.add(item);
    }

    public static void init() {
        // 触发静态初始化
    }
}
