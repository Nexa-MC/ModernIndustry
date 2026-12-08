package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.world.item.Item;

/** MVP 钢铁线用到的原料与副产物（主规格 2.2；矿床与选矿在后续里程碑加入，暂时只能从创造模式取得）。 */
public final class MiItems {
    /** 焦炭：高炉的燃料兼还原剂，焦炉产出。 */
    public static final RegistryRef<Item> COKE = simple("coke");
    /** 焦炭粉：焙烧碳电极的原料。 */
    public static final RegistryRef<Item> COKE_DUST = simple("coke_dust");
    /** 铁精矿：选矿厂产出（磁铁矿 / 赤铁矿）。 */
    public static final RegistryRef<Item> IRON_CONCENTRATE = simple("iron_concentrate");
    /** 炉渣：高炉副产物，以后可做建材。 */
    public static final RegistryRef<Item> SLAG = simple("slag");
    /** 碳电极：电弧炉、铝电解槽消耗。 */
    public static final RegistryRef<Item> CARBON_ELECTRODE = simple("carbon_electrode");

    private MiItems() {}

    private static RegistryRef<Item> simple(String name) {
        RegistryRef<Item> ref = MiRegistries.ITEMS.register(name, () -> new Item(new Item.Properties()));
        MiRegistries.addToCreativeTab(ref);
        return ref;
    }

    public static void init() {
    }
}
