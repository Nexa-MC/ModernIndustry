package io.github.muxue1230.mi.machines.control;

/** 能被基础控制器的 VALVE 指令直接写开度的设施逻辑（例如汽轮机的调速阀被 PLC 接管）。 */
public interface ValveControlled {
    /** @param percent 0–100 手动开度；负数交还自动调节 */
    void setValveOpening(int percent);

    /** 当前开度 0–100。 */
    int valveOpening();
}
