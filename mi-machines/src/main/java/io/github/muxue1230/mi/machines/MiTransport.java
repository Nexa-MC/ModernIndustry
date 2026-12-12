package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.machines.transport.ConveyorBlock;
import io.github.muxue1230.mi.machines.transport.RoboticArmBlock;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** 物流（主规格 5.3 MVP）：传送带、分拣器、机械臂、物流漏斗。 */
public final class MiTransport {
    public static final RegistryRef<ConveyorBlock> CONVEYOR = MiControl.register("conveyor",
            () -> new ConveyorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 3f)
                    .sound(SoundType.METAL).noOcclusion(), false));
    /** 快速传送带：4 tick 一格（5 格/秒）。 */
    public static final RegistryRef<ConveyorBlock> FAST_CONVEYOR = MiControl.register("fast_conveyor",
            () -> new ConveyorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.5f, 3f)
                    .sound(SoundType.METAL).noOcclusion(), false, 4));
    /** 极速传送带：2 tick 一格（10 格/秒）。 */
    public static final RegistryRef<ConveyorBlock> EXPRESS_CONVEYOR = MiControl.register("express_conveyor",
            () -> new ConveyorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5f, 3f)
                    .sound(SoundType.METAL).noOcclusion(), false, 2));
    public static final RegistryRef<ConveyorBlock> SORTER = MiControl.register("sorter",
            () -> new ConveyorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5f, 3f)
                    .sound(SoundType.METAL).noOcclusion(), true));
    public static final RegistryRef<RoboticArmBlock> ROBOTIC_ARM = MiControl.register("robotic_arm",
            () -> new RoboticArmBlock(MiControl.props().noOcclusion()));

    /** 物流漏斗：容器与传送带之间的出入口。 */
    public static final RegistryRef<io.github.muxue1230.mi.machines.transport.FunnelBlock> FUNNEL = MiControl.register("item_funnel",
            () -> new io.github.muxue1230.mi.machines.transport.FunnelBlock(MiControl.props().noOcclusion()));

    public static final RegistryRef<io.github.muxue1230.mi.machines.transport.AssemblyBenchBlock> HAND_ASSEMBLY_BENCH = MiControl.register("hand_assembly_bench",
            () -> new io.github.muxue1230.mi.machines.transport.AssemblyBenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5f).sound(SoundType.WOOD).noOcclusion()));

    /** 手摇破碎台（T0，不用电）。 */
    public static final RegistryRef<io.github.muxue1230.mi.machines.transport.HandCrusherBlock> HAND_CRUSHER = MiControl.register("hand_crusher",
            () -> new io.github.muxue1230.mi.machines.transport.HandCrusherBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(2.5f).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));

    public static final RegistryRef<BlockEntityType<ConveyorBlock.ConveyorBlockEntity>> CONVEYOR_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("conveyor", () -> MiPlatform.get().createBlockEntityType(
                    ConveyorBlock.ConveyorBlockEntity::new, CONVEYOR.get(), FAST_CONVEYOR.get(), EXPRESS_CONVEYOR.get(), SORTER.get()));
    public static final RegistryRef<BlockEntityType<RoboticArmBlock.ArmBlockEntity>> ARM_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("robotic_arm", () -> MiPlatform.get().createBlockEntityType(
                    RoboticArmBlock.ArmBlockEntity::new, ROBOTIC_ARM.get()));

    public static final RegistryRef<BlockEntityType<io.github.muxue1230.mi.machines.transport.AssemblyBenchBlock.BenchBlockEntity>> BENCH_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("hand_assembly_bench", () -> MiPlatform.get().createBlockEntityType(
                    io.github.muxue1230.mi.machines.transport.AssemblyBenchBlock.BenchBlockEntity::new, HAND_ASSEMBLY_BENCH.get()));

    public static final RegistryRef<BlockEntityType<io.github.muxue1230.mi.machines.transport.HandCrusherBlock.CrusherBlockEntity>> HAND_CRUSHER_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("hand_crusher", () -> MiPlatform.get().createBlockEntityType(
                    io.github.muxue1230.mi.machines.transport.HandCrusherBlock.CrusherBlockEntity::new, HAND_CRUSHER.get()));

    public static final RegistryRef<BlockEntityType<io.github.muxue1230.mi.machines.transport.FunnelBlock.FunnelBlockEntity>> FUNNEL_BLOCK_ENTITY =
            MiRegistries.BLOCK_ENTITIES.register("item_funnel", () -> MiPlatform.get().createBlockEntityType(
                    io.github.muxue1230.mi.machines.transport.FunnelBlock.FunnelBlockEntity::new, FUNNEL.get()));

    private MiTransport() {}

    public static void init() {
        MiConstants.id("transport");
    }
}
