package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.energy.CurrentType;

/**
 * 设施逻辑自己决定能源口的电流类型（运行中可切换，例如直流换流站在整流、逆变两种方式间切换）。
 * 没实现这个接口的设施按结构参数 current_in / current_out / grid 判断。
 */
public interface CurrentTyped {
    CurrentType currentIn();

    CurrentType currentOut();

    /** 产出口是否构网。 */
    default boolean outputFormsGrid() {
        return true;
    }

    /** 取用口接错类型时照常工作（整流桥交流侧接直流）。 */
    default boolean inputTolerant() {
        return false;
    }
}
