package io.github.muxue1230.mi.api.port;

import org.jetbrains.annotations.ApiStatus;

/**
 * 令牌桶：端口限速的执行工具。按游戏刻懒补充，不需要每 tick 调用；不存档（重载后视为满桶）。
 * 非线程安全，只在服务端主线程使用。
 */
@ApiStatus.Experimental
public final class TokenBucket {
    private PortRateLimit limit;
    private long tokens;
    private long lastTick = Long.MIN_VALUE;

    public TokenBucket(PortRateLimit limit) {
        this.limit = limit;
        this.tokens = limit.burst();
    }

    public PortRateLimit limit() {
        return limit;
    }

    public void setLimit(PortRateLimit limit) {
        this.limit = limit;
        this.tokens = Math.min(tokens, limit.burst());
    }

    private void refill(long gameTime) {
        if (limit.unlimited()) return;
        if (lastTick == Long.MIN_VALUE) {
            lastTick = gameTime;
            return;
        }
        long dt = gameTime - lastTick;
        if (dt <= 0) return;
        lastTick = gameTime;
        long add = dt > limit.burst() / limit.perTick() + 1 ? limit.burst() : dt * limit.perTick();
        tokens = Math.min(limit.burst(), tokens + add);
    }

    /** 现在最多能通过多少（不扣令牌）。 */
    public long available(long gameTime) {
        if (limit.unlimited()) return Long.MAX_VALUE;
        refill(gameTime);
        return tokens;
    }

    /** 申请至多 want 个令牌。@return 实际批准的数量 */
    public long take(long want, long gameTime) {
        if (want <= 0) return 0;
        if (limit.unlimited()) return want;
        refill(gameTime);
        long n = Math.min(want, tokens);
        tokens -= n;
        return n;
    }
}
