package io.github.muxue1230.mi.logistics.port;

import io.github.muxue1230.mi.api.multiblock.PortRole;
import io.github.muxue1230.mi.multiblock.world.StructureInstance;
import io.github.muxue1230.mi.multiblock.world.StructureWorld;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 端口方块实体（多方块框架 6.1）：结构与外界的唯一接触面。自带小缓冲；
 * 未成型时对外表现为空存储（管道、漏斗无法注入）。是否成型直接查位置索引，端口自身不保存结构状态。
 */
public abstract class PortBlockEntity extends BlockEntity {
    protected PortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public PortRole role() {
        return getBlockState().getBlock() instanceof PortBlock pb ? pb.role() : PortRole.NONE;
    }

    public boolean isInput() {
        return role() == PortRole.INPUT || role() == PortRole.CATALYST;
    }

    public boolean isOutput() {
        return role() == PortRole.OUTPUT || role() == PortRole.BYPRODUCT;
    }

    /** 所属结构已成型并在运行（服务端）。 */
    public boolean isFormed() {
        return level instanceof ServerLevel sl && structure(sl) != null;
    }

    protected @Nullable StructureInstance structure(ServerLevel sl) {
        StructureWorld w = StructureWorlds.getIfPresent(sl);
        return w == null ? null : w.structureAt(worldPosition);
    }

    /** 外部放入物料后唤醒结构。 */
    protected void wake() {
        if (level instanceof ServerLevel sl) {
            StructureWorld w = StructureWorlds.getIfPresent(sl);
            if (w != null) w.wake(worldPosition);
        }
    }

    /**
     * 输出口把缓冲推给相邻方块（多方块框架 6.1「可设自动推出」，MVP 默认开启）。
     * 不推给同一结构的成员，避免出料口直接喂回自己的进料口。
     */
    public void autoPush() {
        if (!(level instanceof ServerLevel sl) || !isOutput() || isEmpty()) return;
        StructureInstance own = structure(sl);
        StructureWorld w = StructureWorlds.getIfPresent(sl);
        for (Direction d : Direction.values()) {
            if (isEmpty()) return;
            BlockPos target = worldPosition.relative(d);
            if (!sl.isLoaded(target)) continue;
            if (own != null && w != null && w.structureAt(target) == own) continue;
            if (sl.getBlockEntity(target) instanceof PortBlockEntity other) {
                if (other.isInput() && other.isFormed()) pushToPort(other);
                continue;
            }
            pushToNeighbor(sl, target, d.getOpposite());
        }
    }

    public abstract boolean isEmpty();

    /** 玩家空手右击时显示的内容摘要。 */
    public abstract net.minecraft.network.chat.Component describe();

    protected abstract void pushToPort(PortBlockEntity target);

    protected abstract void pushToNeighbor(ServerLevel level, BlockPos target, Direction side);

    /** 端口方块被破坏时的处理（物品掉落；流体损失）。 */
    public abstract void onBroken();

    protected static MiPlatform platform() {
        return MiPlatform.get();
    }
}
