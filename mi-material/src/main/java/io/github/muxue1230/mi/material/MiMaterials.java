package io.github.muxue1230.mi.material;

import io.github.muxue1230.mi.api.MiApi;
import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.material.FormKind;
import io.github.muxue1230.mi.api.material.MaterialForm;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.material.alloy.AlloyManager;
import io.github.muxue1230.mi.material.item.MaterialItem;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.Registrar;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** mi-material 的初始化：加载材料、自动注册材料物品、注册合金数据。 */
public final class MiMaterials {
    private static final Map<ResourceLocation, Map<ResourceLocation, RegistryRef<MaterialItem>>> ITEMS = new LinkedHashMap<>();
    private static MaterialRegistryImpl registry;

    private MiMaterials() {}

    public static void init() {
        registry = MaterialLoader.load();
        MiApi.Internal.install(registry);
        Map<String, Registrar<Item>> registrars = new HashMap<>();
        for (MaterialDefinition material : registry.materials()) {
            String ns = material.id().getNamespace();
            Registrar<Item> registrar = ns.equals(MiConstants.MOD_ID) ? MiRegistries.ITEMS
                    : registrars.computeIfAbsent(ns, n -> MiPlatform.get().registrar(Registries.ITEM, n));
            for (ResourceLocation formId : material.forms()) {
                MaterialForm form = MaterialForms.get(formId).orElseThrow();
                if (form.kind() != FormKind.ITEM) continue; // 流体形态由平台层生成
                if (material.existingItems().containsKey(formId)) continue; // 映射到已有物品（如原版铁锭）
                String path = material.id().getPath() + form.itemSuffix();
                RegistryRef<MaterialItem> ref = registrar.register(path,
                        () -> new MaterialItem(material, form, new Item.Properties()));
                ITEMS.computeIfAbsent(material.id(), k -> new LinkedHashMap<>()).put(formId, ref);
                MiRegistries.addToCreativeTab(ref);
            }
        }
        MiPlatform.get().events().registerServerReloadListener(MiConstants.id("alloys"), AlloyManager.INSTANCE);
    }

    public static MaterialRegistryImpl registry() {
        return registry;
    }

    /** 查找某材料某形态对应的物品：自动生成的材料物品，或 existing_items 映射的已有物品。 */
    public static Optional<Item> item(ResourceLocation material, ResourceLocation form) {
        var def = registry.materials().stream().filter(m -> m.id().equals(material)).findFirst();
        if (def.isPresent() && def.get().existingItems().containsKey(form)) {
            return BuiltInRegistries.ITEM.getOptional(def.get().existingItems().get(form));
        }
        var forms = ITEMS.get(material);
        if (forms == null) return Optional.empty();
        var ref = forms.get(form);
        return ref == null ? Optional.empty() : Optional.of(ref.get());
    }

    public static Map<ResourceLocation, Map<ResourceLocation, RegistryRef<MaterialItem>>> items() {
        return ITEMS;
    }
}
