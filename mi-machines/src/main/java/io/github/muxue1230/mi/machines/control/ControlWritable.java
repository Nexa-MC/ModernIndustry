package io.github.muxue1230.mi.machines.control;

/** 设施逻辑接受 PLC 写入的字段（例如发电机的转速设定、励磁）。字段名大写。 */
public interface ControlWritable {
    boolean writeControl(String field, double value);
}
