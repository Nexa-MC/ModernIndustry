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

    /** 出料口、水泵等源头自带的扬程（相当于内置的输送泵）：默认 1 bar。 */
    long DEFAULT_HEAD_PA = 100_000;

    /**
     * 作为源头时附加的驱动压力 Pa（压差流量，路线 #4）：管网的驱动压力 = 流体自身压力 + 扬程。
     * 扬程只推动流动，不会抬高送达流体的压力。
     */
    default long pumpHead() {
        return DEFAULT_HEAD_PA;
    }

    /**
     * 作为接收端时的背压（绝对压力 Pa）：驱动压力不高于背压时管网不向它送流体，也不会倒流。
     * 默认一个大气压；装着气体的端口返回气体当前的压力。
     */
    default long backPressure() {
        return io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA;
    }

    /** 不同的面是不同的端（阀门：背面进、正面出）。管道网络按贴着自己管道的那一面取端。 */
    @ApiStatus.Experimental
    interface Sided {
        @org.jetbrains.annotations.Nullable FluidEndpoint endpoint(net.minecraft.core.Direction side);
    }
}
