package io.github.muxue1230.mi.logistics.pipe;

import io.github.muxue1230.mi.logistics.fluid.TemperedFluid;

/** 管道网络一端的设备：流体口、水泵。外部模组的容器经平台流体能力接入，不需要实现它。 */
public interface FluidEndpoint {
    /** 现在能送进管道的流体（数量与温度）；空表示不供给。 */
    TemperedFluid offer();

    /** 被管道取走。@return 实际取走的 */
    TemperedFluid take(long amount);

    /** 管道送来流体。@return 实际接收的 mB */
    long receive(TemperedFluid fluid, boolean simulate);
}
