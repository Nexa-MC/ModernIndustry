package io.github.muxue1230.mi.neoforge.client;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.material.MiMaterials;
import io.github.muxue1230.mi.material.item.MaterialItem;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** 客户端：材料物品按材料颜色着色（形态共用模板贴图）。 */
@EventBusSubscriber(modid = MiConstants.MOD_ID, value = Dist.CLIENT)
public final class MiNeoForgeClient {
    private MiNeoForgeClient() {}

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        Item[] items = MiMaterials.items().values().stream()
                .flatMap(m -> m.values().stream())
                .map(ref -> (Item) ref.get())
                .toArray(Item[]::new);
        event.register((stack, tintIndex) -> tintIndex == 0 && stack.getItem() instanceof MaterialItem mi
                ? 0xFF000000 | mi.color() : 0xFFFFFFFF, items);
    }
}
