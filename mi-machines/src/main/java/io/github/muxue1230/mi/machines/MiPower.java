package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.machines.power.CreativeSourceBlock;
import io.github.muxue1230.mi.machines.power.EnergyPortBlock;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

/** 能源口与创造模式能源。电网、传动轴网络在后续里程碑接入世界。 */
public final class MiPower {
    /** LV 电能输入口：缓冲 1 秒的 LV 回路上限（32 kJ）。 */
    public static final RegistryRef<EnergyPortBlock> LV_ENERGY_PORT = register("lv_energy_port", () -> new EnergyPortBlock(props(),
            PortType.ENERGY, EnergyMedium.ELECTRIC, VoltageTier.LV, VoltageTier.LV.lineCapacity()), Rarity.COMMON);
    /** 机械轴口：缓冲 20 kJ，记录转速。 */
    public static final RegistryRef<EnergyPortBlock> SHAFT_PORT = register("shaft_port", () -> new EnergyPortBlock(props(),
            PortType.SHAFT, EnergyMedium.MECHANICAL, null, 20_000), Rarity.COMMON);

    public static final RegistryRef<CreativeSourceBlock> CREATIVE_MOTOR = register("creative_motor",
            () -> new CreativeSourceBlock(props(), EnergyMedium.MECHANICAL, 120), Rarity.EPIC);
    public static final RegistryRef<CreativeSourceBlock> CREATIVE_GENERATOR = register("creative_generator",
            () -> new CreativeSourceBlock(props(), EnergyMedium.ELECTRIC, 0), Rarity.EPIC);

    public static final RegistryRef<BlockEntityType<EnergyPortBlockEntity>> ENERGY_PORT_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("energy_port", () -> MiPlatform.get().createBlockEntityType(
                    EnergyPortBlockEntity::new, LV_ENERGY_PORT.get(), SHAFT_PORT.get()));
    public static final RegistryRef<BlockEntityType<CreativeSourceBlock.CreativeSourceBlockEntity>> CREATIVE_SOURCE_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("creative_source", () -> MiPlatform.get().createBlockEntityType(
                    CreativeSourceBlock.CreativeSourceBlockEntity::new, CREATIVE_MOTOR.get(), CREATIVE_GENERATOR.get()));

    private MiPower() {}

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static <B extends Block> RegistryRef<B> register(String name, Supplier<B> factory, Rarity rarity) {
        RegistryRef<B> block = MiRegistries.BLOCKS.register(name, factory);
        RegistryRef<BlockItem> item = MiRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().rarity(rarity)));
        MiRegistries.addToCreativeTab(item);
        return block;
    }

    public static void init() {
        MiConstants.id("power"); // 触发静态初始化
    }
}
