package io.github.muxue1230.mi.api.multiblock;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** 功能模块方块（加热、搅拌、催化床……）。装进结构模块槽后向结构贡献能力。 */
public interface ModuleBlock {
    /** 模块类型，结构定义的模块槽按它限制允许放什么。 */
    ResourceLocation moduleType(BlockState state);

    /** 本模块贡献的能力。 */
    CapabilitySet capabilities(BlockState state);
}
