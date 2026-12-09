package io.github.muxue1230.mi.api.port;

import org.jetbrains.annotations.ApiStatus;

/**
 * 端口吞吐上限（多方块框架 6.1、仓储设计稿）：每 tick 补充 {@code perTick} 个令牌，最多积攒 {@code burst} 个。
 * 物品按个数、流体按 mB 计。{@link #UNLIMITED} 表示不限速。
 */
@ApiStatus.Experimental
public record PortRateLimit(long perTick, long burst) {
    public static final PortRateLimit UNLIMITED = new PortRateLimit(Long.MAX_VALUE, Long.MAX_VALUE);

    public PortRateLimit {
        if (perTick <= 0 || burst <= 0) throw new IllegalArgumentException("限速必须为正：" + perTick + "/" + burst);
    }

    /** 每 tick perTick，突发上限为一秒的量。 */
    public static PortRateLimit perTick(long perTick) {
        return perTick == Long.MAX_VALUE ? UNLIMITED : new PortRateLimit(perTick, Math.multiplyHigh(perTick, 20) != 0 ? Long.MAX_VALUE : perTick * 20);
    }

    public boolean unlimited() {
        return perTick == Long.MAX_VALUE;
    }

    /** 端口方块实体若有自己的限速（衍生模组的存取口），实现它；Core 的能力包装层会遵守。 */
    @ApiStatus.Experimental
    public interface Limited {
        PortRateLimit rateLimit();

        TokenBucket bucket();
    }
}
