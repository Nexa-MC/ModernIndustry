package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** 端口方块实现此接口，供结构匹配识别端口类型。 */
public interface PortBlock {
    PortType portType(BlockState state);

    /** 由方块变体固定的角色（如「出铁口」固定为 OUTPUT）；为空时由端口 GUI 或结构默认值决定。 */
    default Optional<PortRole> fixedRole(BlockState state) {
        return Optional.empty();
    }
}
