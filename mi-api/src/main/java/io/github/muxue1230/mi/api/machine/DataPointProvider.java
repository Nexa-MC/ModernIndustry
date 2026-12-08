package io.github.muxue1230.mi.api.machine;

/** 能向信息网络公开数据点的对象（设备、结构、网络节点）。第三方设备实现它即可被 PLC 读取。 */
public interface DataPointProvider {
    void writeDataPoints(DataPointSink sink);
}
