package io.github.muxue1230.mi.machines.control;

/** 设施逻辑向基础控制器公开的读数（例如装了电能计量表的变电站公开功率）。 */
public interface ControlReadable {
    /** @return 读数；NaN 表示没有读数（控制器改读运行状态 1 / 0） */
    double controlValue();
}
