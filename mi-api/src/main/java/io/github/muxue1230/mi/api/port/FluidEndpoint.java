package io.github.muxue1230.mi.api.port;

import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import org.jetbrains.annotations.ApiStatus;

/**
 * 流体端口契约（多方块框架 6.1）：管道网络与其他设备通过它与端口交换流体，流体的温度、压力、纯度随之保留。
 * Core 的流体口、水泵实现它；衍生模组的端口方块实体实现它即可接入 Core 的管道网络。
 * 角色与成型状态由实现自己判断：进料口 {@link #offer()} 为空，出料口 {@link #receive} 返回 0，未成型时两者都不工作。
 */
@ApiStatus.Experimental
public interface FluidEndpoint {
    /** 现在能送出的流体（数量与状态）；空表示不供给。 */
    TemperedFluid offer();

    /** 被取走至多 amount mB。@return 实际取走的 */
    TemperedFluid take(long amount);

    /** 送来流体。@return 实际接收的 mB */
    long receive(TemperedFluid fluid, boolean simulate);

    /** 不同的面是不同的端（阀门：背面进、正面出）。管道网络按贴着自己管道的那一面取端。 */
    @ApiStatus.Experimental
    interface Sided {
        @org.jetbrains.annotations.Nullable FluidEndpoint endpoint(net.minecraft.core.Direction side);
    }
}
