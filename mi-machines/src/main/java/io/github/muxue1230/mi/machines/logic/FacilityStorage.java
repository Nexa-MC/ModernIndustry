package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.logistics.port.ItemPortBlockEntity;
import io.github.muxue1230.mi.multiblock.StructureRegistry;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 设施自带的少量存储：进出料口不再是必需的，没有端口时设施从这里取料、往这里出料。
 * 实现上是几只不放进世界的端口方块实体（位置记在控制器上），所以工艺逻辑可以像对待真实端口一样使用它们；
 * 有真实端口时，进料两边都取，出料先送真实端口、放不下再进内部存储。
 *
 * <p>物品：进料 9 格、出料 9 格，只能在设施界面里手动放取（不对外暴露能力）。流体：只有出料 3 罐，
 * 只在结构里没有流体口时使用，存满后设施停下；流体和气体没有端口既灌不进也取不出。
 * 结构定义里声明了物品 / 流体端口的设施才有对应的内部存储。内容跟随控制器保存，控制器被破坏时物品掉在原地，流体散失。</p>
 */
public final class FacilityStorage implements ControllerBlockEntity.Attachment {
    public static final int FLUID_IN = 0, FLUID_OUT = 3;

    private final ControllerBlockEntity owner;
    private final ItemPortBlockEntity itemIn;
    private final ItemPortBlockEntity itemOut;
    private final List<FluidPortBlockEntity> fluidIn;
    private final List<FluidPortBlockEntity> fluidOut;

    private FacilityStorage(ControllerBlockEntity owner) {
        this.owner = owner;
        BlockPos pos = owner.getBlockPos();
        itemIn = new ItemPortBlockEntity(pos, MiLogistics.ITEM_INPUT_PORT.get().defaultBlockState());
        itemOut = new ItemPortBlockEntity(pos, MiLogistics.ITEM_OUTPUT_PORT.get().defaultBlockState());
        fluidIn = java.util.stream.IntStream.range(0, FLUID_IN)
                .mapToObj(i -> new FluidPortBlockEntity(pos, MiLogistics.FLUID_INPUT_PORT.get().defaultBlockState())).toList();
        fluidOut = java.util.stream.IntStream.range(0, FLUID_OUT)
                .mapToObj(i -> new FluidPortBlockEntity(pos, MiLogistics.FLUID_OUTPUT_PORT.get().defaultBlockState())).toList();
    }

    public static void init() {
        ControllerBlockEntity.attachmentFactory = FacilityStorage::new;
    }

    /** 控制器的内部存储；不是设施控制器或还没成型时为 null。 */
    public static @Nullable FacilityStorage of(Level level, BlockPos controller) {
        if (!(level.getBlockEntity(controller) instanceof ControllerBlockEntity be)) return null;
        return be.attachment() instanceof FacilityStorage fs ? fs.bind() : null;
    }

    private FacilityStorage bind() {
        Level level = owner.getLevel();
        if (level != null && itemIn.getLevel() != level) {
            itemIn.setLevel(level);
            itemOut.setLevel(level);
            fluidIn.forEach(p -> p.setLevel(level));
            fluidOut.forEach(p -> p.setLevel(level));
        }
        return this;
    }

    private boolean declares(PortType type) {
        if (owner.definitionId() == null) return false;
        StructureDefinition def = StructureRegistry.INSTANCE.get(owner.definitionId()).orElse(null);
        return def != null && def.ports().containsKey(type) && !def.parameters().getBoolean("no_internal_storage");
    }

    public boolean hasItems() {
        return declares(PortType.ITEM);
    }

    public boolean hasFluids() {
        return declares(PortType.FLUID);
    }

    public @Nullable ItemPortBlockEntity itemIn() {
        return hasItems() ? itemIn : null;
    }

    public @Nullable ItemPortBlockEntity itemOut() {
        return hasItems() ? itemOut : null;
    }

    public List<FluidPortBlockEntity> fluidIn() {
        return hasFluids() ? fluidIn : List.of();
    }

    public List<FluidPortBlockEntity> fluidOut() {
        return hasFluids() ? fluidOut : List.of();
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("item_in", itemIn.saveWithoutMetadata(registries));
        tag.put("item_out", itemOut.saveWithoutMetadata(registries));
        ListTag fi = new ListTag(), fo = new ListTag();
        for (FluidPortBlockEntity p : fluidIn) fi.add(p.saveWithoutMetadata(registries));
        for (FluidPortBlockEntity p : fluidOut) fo.add(p.saveWithoutMetadata(registries));
        tag.put("fluid_in", fi);
        tag.put("fluid_out", fo);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        itemIn.loadWithComponents(tag.getCompound("item_in"), registries);
        itemOut.loadWithComponents(tag.getCompound("item_out"), registries);
        ListTag fi = tag.getList("fluid_in", 10), fo = tag.getList("fluid_out", 10);
        for (int i = 0; i < Math.min(fi.size(), fluidIn.size()); i++) fluidIn.get(i).loadWithComponents(fi.getCompound(i), registries);
        for (int i = 0; i < Math.min(fo.size(), fluidOut.size()); i++) fluidOut.get(i).loadWithComponents(fo.getCompound(i), registries);
    }

    @Override
    public void drop(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, itemIn.items());
        Containers.dropContents(level, pos, itemOut.items());
        itemIn.items().clear();
        itemOut.items().clear();
    }

    /** 内容变化：控制器存档。 */
    public void changed() {
        owner.setChanged();
    }
}
