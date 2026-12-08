package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.core.BlockPos;

/** 已成型结构中的一个端口：位置、类型和成型时分配的角色。 */
public record PortInfo(BlockPos pos, PortType type, PortRole role) {
}
