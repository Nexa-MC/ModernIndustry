package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.world.item.Item;

/** MVP 钢铁线用到的原料与副产物（主规格 2.2；矿床在后续里程碑加入）。 */
public final class MiItems {
    /** 焦炭：高炉的燃料兼还原剂，焦炉产出。 */
    public static final RegistryRef<Item> COKE = simple("coke");
    /** 焦炭粉：焙烧碳电极的原料。 */
    public static final RegistryRef<Item> COKE_DUST = simple("coke_dust");
    /** 铁精矿：选矿厂产出（磁铁矿 / 赤铁矿）。 */
    public static final RegistryRef<Item> IRON_CONCENTRATE = simple("iron_concentrate");
    /** 碎铁矿：颚式破碎机产出，进磨矿浮选。 */
    public static final RegistryRef<Item> CRUSHED_IRON_ORE = simple("crushed_iron_ore");
    /** 未分选铁矿浆：浮选缺水或缺药剂时只磨不选的产物，可以再送回浮选。 */
    public static final RegistryRef<Item> IRON_ORE_SLURRY = simple("iron_ore_slurry");
    /** 尾矿：浮选废料，以后做水泥、砖或进尾矿库。 */
    public static final RegistryRef<Item> TAILINGS = simple("tailings");
    /** 石英砂：铁矿浮选的伴生副产物。 */
    public static final RegistryRef<Item> QUARTZ_SAND = simple("quartz_sand");
    /** 灰渣：锅炉烧煤、焦炭的副产物，以后可制砖。 */
    public static final RegistryRef<Item> ASH = simple("ash");
    /** 钢渣：转炉副产物。 */
    public static final RegistryRef<Item> STEEL_SLAG = simple("steel_slag");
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
