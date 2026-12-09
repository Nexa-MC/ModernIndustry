package io.github.muxue1230.mi.api.control;

import org.jetbrains.annotations.ApiStatus;

/**
 * 接在数据线缆上的设备（传感器、设施控制器、阀门……）的名字。基础控制器的规则表按名字引用它们。
 * 玩家用改过名的命名牌右键设备即可改名；没改名时用默认名（传感器类型、结构名等）。
 */
@ApiStatus.Experimental
public interface DataLabeled {
    String label();

    void setLabel(String label);
}
