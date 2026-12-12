package io.github.muxue1230.mi.logistics;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.logistics.pipe.FluidNetworks;
import io.github.muxue1230.mi.logistics.pipe.PipeBlock;
import io.github.muxue1230.mi.logistics.pipe.ValveBlock;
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

/** mi-logistics 的初始化：端口方块、管道与阀门、流体热物性数据。传送带等物流设备在 mi-machines 的 transport。 */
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

    /**
     * 流体管道：铜管（≤ 250 °C、16 bar，500 mB/s）、钢管（≤ 600 °C、64 bar，1000 mB/s）、
     * 耐火内衬管（≤ 1800 °C、6 bar，500 mB/s，散热小，运金属液）。散热系数是每格 W/K。
     */
    public static final RegistryRef<PipeBlock> COPPER_FLUID_PIPE = pipe("copper_fluid_pipe", 250, 500, 2.0, 16);
    public static final RegistryRef<PipeBlock> STEEL_FLUID_PIPE = pipe("steel_fluid_pipe", 600, 1000, 2.0, 64);
    public static final RegistryRef<PipeBlock> LINED_FLUID_PIPE = pipe("lined_fluid_pipe", 1800, 500, 0.2, 6, true);
    /** 保温钢管：钢管外包保温层，散热只有钢管的十分之一。 */
    public static final RegistryRef<PipeBlock> INSULATED_STEEL_FLUID_PIPE = pipe("insulated_steel_fluid_pipe", 600, 1000, 0.2, 64, false);
    /** 不锈钢管：≤ 800 °C、100 bar，1500 mB/s，耐酸碱腐蚀（T3）。 */
    public static final RegistryRef<PipeBlock> STAINLESS_STEEL_FLUID_PIPE = pipe("stainless_steel_fluid_pipe", 800, 1500, 2.0, 100, true);
    /** 阀门：背面进、正面出，扳手调开度，红石信号关闭。 */
    public static final RegistryRef<ValveBlock> VALVE = valve();
    /** 高压管：合金钢，≤ 400 °C、250 bar，2000 mB/s，接气体压缩机出口。 */
    public static final RegistryRef<PipeBlock> HIGH_PRESSURE_PIPE = pipe("high_pressure_pipe", 400, 2000, 2.0, 250);

    public static final RegistryRef<BlockEntityType<ValveBlock.ValveBlockEntity>> VALVE_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("valve", () -> MiPlatform.get().createBlockEntityType(
                    ValveBlock.ValveBlockEntity::new, VALVE.get()));

    private MiLogistics() {}

    private static RegistryRef<ValveBlock> valve() {
        RegistryRef<ValveBlock> block = MiRegistries.BLOCKS.register("valve", () -> new ValveBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(3f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
        RegistryRef<BlockItem> item = MiRegistries.ITEMS.register("valve", () -> new BlockItem(block.get(), new Item.Properties()));
        MiRegistries.addToCreativeTab(item);
        return block;
    }

    private static RegistryRef<PipeBlock> pipe(String name, double maxCelsius, long mbPerSecond, double loss, double maxBar) {
        return pipe(name, maxCelsius, mbPerSecond, loss, maxBar, false);
    }

    private static RegistryRef<PipeBlock> pipe(String name, double maxCelsius, long mbPerSecond, double loss, double maxBar, boolean resistant) {
        RegistryRef<PipeBlock> block = MiRegistries.BLOCKS.register(name, () -> new PipeBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.COPPER).noOcclusion(), maxCelsius, mbPerSecond, loss, maxBar, resistant));
        RegistryRef<BlockItem> item = MiRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        MiRegistries.addToCreativeTab(item);
        return block;
    }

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
        MiPlatform.get().events().onLevelTickEnd(FluidNetworks::tickEnd);
    }
}
