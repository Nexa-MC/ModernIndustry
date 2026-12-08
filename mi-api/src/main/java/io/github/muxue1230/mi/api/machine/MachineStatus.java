package io.github.muxue1230.mi.api.machine;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * 统一机器状态机（主规格 8.1）：单方块设备与多方块设施共用。
 * 每个状态都附带一个 {@link ReasonCode}，并作为数据点暴露给 PLC。
 */
public enum MachineStatus implements StringRepresentable {
    /** 关闭：被玩家或 PLC 停机。 */
    OFF("off"),
    /** 空闲：可以运行，但没有可做的工艺。 */
    IDLE("idle"),
    /** 运行中。 */
    RUNNING("running"),
    /** 阻塞：缺料、出料满、缺能等可自动恢复的原因。 */
    BLOCKED("blocked"),
    /** 故障：需要人工处理（损毁、冻槽、内衬磨尽……）。 */
    FAULT("fault");

    public static final StringRepresentable.EnumCodec<MachineStatus> CODEC = StringRepresentable.fromEnum(MachineStatus::values);
    private final String name;

    MachineStatus(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean isWorking() {
        return this == RUNNING;
    }
}
