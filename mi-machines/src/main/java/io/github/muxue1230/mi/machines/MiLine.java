package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.logistics.port.PortBlock;
import io.github.muxue1230.mi.machines.line.LinkPortBlockEntity;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** 组合式产线（连铸轧制线）：连接口与轧辊。 */
public final class MiLine {
    public static final RegistryRef<PortBlock> LINK_INPUT_PORT = link("link_input_port", PortRole.LINK_IN);
    public static final RegistryRef<PortBlock> LINK_OUTPUT_PORT = link("link_output_port", PortRole.LINK_OUT);

    public static final RegistryRef<BlockEntityType<LinkPortBlockEntity>> LINK_PORT_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("link_port", () -> MiPlatform.get().createBlockEntityType(
                    LinkPortBlockEntity::new, LINK_INPUT_PORT.get(), LINK_OUTPUT_PORT.get()));

    /** 平辊：轧板。 */
    public static final RegistryRef<Item> FLAT_ROLL = roll("flat_roll");
    /** 孔型辊：轧棒、线。 */
    public static final RegistryRef<Item> GROOVE_ROLL = roll("groove_roll");
    /** 穿孔辊：轧无缝管。 */
    public static final RegistryRef<Item> PIERCING_ROLL = roll("piercing_roll");

    private MiLine() {}

    private static RegistryRef<PortBlock> link(String name, PortRole role) {
        RegistryRef<PortBlock> block = MiRegistries.BLOCKS.register(name, () -> new PortBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops(),
                PortType.LINK, role, LinkPortBlockEntity::new));
        RegistryRef<BlockItem> item = MiRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        MiRegistries.addToCreativeTab(item);
        return block;
    }

    /** 轧辊寿命：每过一块坯磨损 1（设施规格只说「辊有耐久」，数值取 2000 块坯，约半小时满负荷）。 */
    public static final int ROLL_LIFE = 2000;

    private static RegistryRef<Item> roll(String name) {
        RegistryRef<Item> ref = MiRegistries.ITEMS.register(name, () -> new Item(new Item.Properties().durability(ROLL_LIFE)));
        MiRegistries.addToCreativeTab(ref);
        return ref;
    }

    public static void init() {
    }
}
