package io.github.muxue1230.mi.logistics;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.PortBlock;
import io.github.muxue1230.mi.logistics.port.PortBlockEntity;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.function.BiFunction;

/** mi-logistics 的初始化：端口方块、流体热物性数据。管道、储罐、传送带在后续里程碑加入。 */
public final class MiLogistics {
    public static final RegistryRef<PortBlock> ITEM_INPUT_PORT = port("item_input_port", PortType.ITEM, PortRole.INPUT, ItemPortBlockEntity::new);
    public static final RegistryRef<PortBlock> ITEM_OUTPUT_PORT = port("item_output_port", PortType.ITEM, PortRole.OUTPUT, ItemPortBlockEntity::new);
    public static final RegistryRef<PortBlock> FLUID_INPUT_PORT = port("fluid_input_port", PortType.FLUID, PortRole.INPUT, FluidPortBlockEntity::new);
    public static final RegistryRef<PortBlock> FLUID_OUTPUT_PORT = port("fluid_output_port", PortType.FLUID, PortRole.OUTPUT, FluidPortBlockEntity::new);

    public static final RegistryRef<BlockEntityType<ItemPortBlockEntity>> ITEM_PORT_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("item_port", () -> MiPlatform.get().createBlockEntityType(
                    ItemPortBlockEntity::new, ITEM_INPUT_PORT.get(), ITEM_OUTPUT_PORT.get()));
    public static final RegistryRef<BlockEntityType<FluidPortBlockEntity>> FLUID_PORT_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("fluid_port", () -> MiPlatform.get().createBlockEntityType(
                    FluidPortBlockEntity::new, FLUID_INPUT_PORT.get(), FLUID_OUTPUT_PORT.get()));

    private MiLogistics() {}

    private static RegistryRef<PortBlock> port(String name, PortType type, PortRole role,
                                               BiFunction<BlockPos, BlockState, ? extends PortBlockEntity> factory) {
        RegistryRef<PortBlock> block = MiRegistries.BLOCKS.register(name, () -> new PortBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops(), type, role, factory));
        RegistryRef<BlockItem> item = MiRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        MiRegistries.addToCreativeTab(item);
        return block;
    }

    public static void init() {
        MiPlatform.get().events().registerServerReloadListener(MiConstants.id("fluid_properties"), FluidPropertiesManager.INSTANCE);
    }
}
