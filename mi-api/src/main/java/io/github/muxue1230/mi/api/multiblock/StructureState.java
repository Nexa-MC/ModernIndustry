package io.github.muxue1230.mi.api.multiblock;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * 多方块生命周期（多方块框架第 5 节）：
 * UNFORMED → FORMING → FORMED ⇄ SUSPENDED；FORMED → INVALIDATED → FORMING。
 * FORMED 内部的 IDLE / RUNNING / FAULT 由 {@link io.github.muxue1230.mi.api.machine.MachineStatus} 表达。
 */
public enum StructureState implements StringRepresentable {
    UNFORMED("unformed"),
    FORMING("forming"),
    FORMED("formed"),
    /** 有成员区块未加载：保存完整状态，不 tick。 */
    SUSPENDED("suspended"),
    /** 局部复验失败：冻结库存与业务状态，等待玩家修复后用扳手重新成型。 */
    INVALIDATED("invalidated"),
    /** 结构定义已被删除：只允许取出库存。 */
    ORPHANED("orphaned");

    public static final StringRepresentable.EnumCodec<StructureState> CODEC = StringRepresentable.fromEnum(StructureState::values);
    private final String name;

    StructureState(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** 结构是否占用位置索引（FORMED 与 SUSPENDED 都占用）。 */
    public boolean holdsIndex() {
        return this == FORMED || this == SUSPENDED;
    }
}
