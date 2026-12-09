package io.github.muxue1230.mi.machines.module;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.capability.StructureCapability;
import io.github.muxue1230.mi.api.multiblock.ModuleBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

/**
 * 功能模块方块（多方块框架 4.3）：装进结构的模块槽，向结构贡献能力。
 * 例如制酸塔的五氧化二钒催化床（catalyst/vanadium_pentoxide）、机加工中心的车 / 铣 / 钻 / 磨工位（operation/*）。
 */
public class MachineModuleBlock extends io.github.muxue1230.mi.multiblock.block.CasingBlock implements ModuleBlock {
    private final ResourceLocation type;
    private final CapabilitySet capabilities;

    public MachineModuleBlock(Properties properties, ResourceLocation type, Map<StructureCapability, Long> capabilities) {
        super(properties);
        this.type = type;
        this.capabilities = CapabilitySet.of(capabilities);
    }

    @Override
    public ResourceLocation moduleType(BlockState state) {
        return type;
    }

    @Override
    public CapabilitySet capabilities(BlockState state) {
        return capabilities;
    }
}
