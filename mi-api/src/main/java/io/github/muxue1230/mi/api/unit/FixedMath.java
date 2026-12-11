package io.github.muxue1230.mi.api.unit;

import java.math.BigInteger;

/**
 * 定点（long）运算的溢出保护（路线 #6）。
 * <p>
 * 运行期的能量、流量、容量都是 long 定点数，乘上 tick 数、功率、段数后可能越界；越界后的回绕会把「很多」变成负数，
 * 进而凭空产出或吞掉资源。运行期一律饱和到 {@link Long#MAX_VALUE} / {@link Long#MIN_VALUE}，不在 tick 里抛异常；
 * 加载数据时需要拒绝非法值的地方直接用 {@code Math.*Exact}。
 */
public final class FixedMath {
    private FixedMath() {}

    /** 饱和加法。 */
    public static long add(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) return a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        return r;
    }

    /** 饱和减法。 */
    public static long sub(long a, long b) {
        long r = a - b;
        if (((a ^ b) & (a ^ r)) < 0) return a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
        return r;
    }

    /** 饱和乘法。 */
    public static long mul(long a, long b) {
        long hi = Math.multiplyHigh(a, b);
        long lo = a * b;
        if ((hi == 0 && lo >= 0) || (hi == -1 && lo < 0)) return lo;
        return (a ^ b) < 0 ? Long.MIN_VALUE : Long.MAX_VALUE;
    }

    /** a × b ÷ c（向零取整），中间积不受 long 范围限制，结果饱和。c 为 0 时抛 {@link ArithmeticException}。 */
    public static long mulDiv(long a, long b, long c) {
        if (c == 0) throw new ArithmeticException("除数为 0");
        long hi = Math.multiplyHigh(a, b);
        long lo = a * b;
        if ((hi == 0 && lo >= 0) || (hi == -1 && lo < 0)) {
            if (lo == Long.MIN_VALUE && c == -1) return Long.MAX_VALUE;
            return lo / c;
        }
        BigInteger r = BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)).divide(BigInteger.valueOf(c));
        return clamp(r);
    }

    /** 收窄到 int，饱和。 */
    public static int toInt(long v) {
        return v > Integer.MAX_VALUE ? Integer.MAX_VALUE : v < Integer.MIN_VALUE ? Integer.MIN_VALUE : (int) v;
    }

    private static long clamp(BigInteger r) {
        if (r.bitLength() < 64) return r.longValue();
        return r.signum() > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
    }
}
