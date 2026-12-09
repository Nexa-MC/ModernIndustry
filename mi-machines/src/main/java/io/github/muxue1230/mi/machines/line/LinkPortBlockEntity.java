package io.github.muxue1230.mi.machines.line;

import io.github.muxue1230.mi.logistics.port.PortBlockEntity;
import io.github.muxue1230.mi.machines.MiLine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** 连接口（多方块框架 3.3）：组合式产线成员之间传递工件。本身不存东西，工件在产线站的逻辑里。 */
public class LinkPortBlockEntity extends PortBlockEntity {
    public LinkPortBlockEntity(BlockPos pos, BlockState state) {
        super(MiLine.LINK_PORT_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public boolean isEmpty() {
        return true;
    }

    @Override
    public Component describe() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId()).append(" · ")
                .append(Component.translatable(isFormed() ? "mi.port.formed" : "mi.port.unformed"));
    }

    @Override
    protected void pushToPort(PortBlockEntity target) {}

    @Override
    protected void pushToNeighbor(ServerLevel level, BlockPos target, Direction side) {}

    @Override
    public void onBroken() {}
}
