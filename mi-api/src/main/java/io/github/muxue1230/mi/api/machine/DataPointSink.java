package io.github.muxue1230.mi.api.machine;

/**
 * 设备向信息网络公开数据点的写入口（主规格 5.4、8.1）。
 * 变量按名字寻址，例如 {@code 高炉1.炉温}；这里只给出设备内部的局部名，前缀由数据域决定。
 */
public interface DataPointSink {
    void put(String name, long value);

    void put(String name, double value);

    void put(String name, boolean value);

    void put(String name, String value);
}
