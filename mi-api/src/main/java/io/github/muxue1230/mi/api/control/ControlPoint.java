package io.github.muxue1230.mi.api.control;

import org.jetbrains.annotations.ApiStatus;

/**
 * 信息网络上可读写的设备（主规格 5.4 执行器）：贴着数据线缆、有标签，PLC 用「标签.字段」读写。
 * 字段名不分大小写；约定 RUN（1 运行 / 0 停）读写启停，空字段读主读数。
 * 第三方设备的方块实体实现它即可被 PLC 控制。
 */
@ApiStatus.Experimental
public interface ControlPoint extends DataLabeled {
    /** @param field 大写字段名，空串表示主读数 @return 读数；不认识的字段返回 NaN */
    double readControl(String field);

    /** @return 认识这个字段并已写入 */
    default boolean writeControl(String field, double value) {
        return false;
    }
}
