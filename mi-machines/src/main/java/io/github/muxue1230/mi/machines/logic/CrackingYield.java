package io.github.muxue1230.mi.machines.logic;

/**
 * 裂解收率随炉管出口温度变化（设施规格 8.2）：配方写的是 850 °C 时的收率，这里给出相对倍数。
 * <ul>
 *   <li>780 °C 以下不裂解；</li>
 *   <li>温度低（裂解深度浅）：乙烯少、丙烯相对多，剩下的变成燃料气；</li>
 *   <li>乙烯约 875 °C 最高（×1.06），再往上过度裂解，乙烯、丙烯都转成燃料气。</li>
 * </ul>
 * 物料守恒：燃料气 = 配方总产出 − 乙烯 − 丙烯。
 */
public final class CrackingYield {
    public static final double MIN_CELSIUS = 780;
    private static final double[][] ETHYLENE = {{780, 0.5}, {850, 1.0}, {875, 1.06}, {950, 0.7}, {1100, 0.3}};
    private static final double[][] PROPYLENE = {{780, 1.15}, {820, 1.15}, {850, 1.0}, {950, 0.5}, {1100, 0.2}};

    private CrackingYield() {}

    public static double ethylene(double celsius) {
        return celsius < MIN_CELSIUS ? 0 : interp(ETHYLENE, celsius);
    }

    public static double propylene(double celsius) {
        return celsius < MIN_CELSIUS ? 0 : interp(PROPYLENE, celsius);
    }

    static double interp(double[][] t, double x) {
        if (x <= t[0][0]) return t[0][1];
        for (int i = 1; i < t.length; i++) {
            if (x <= t[i][0]) {
                double f = (x - t[i - 1][0]) / (t[i][0] - t[i - 1][0]);
                return t[i - 1][1] + f * (t[i][1] - t[i - 1][1]);
            }
        }
        return t[t.length - 1][1];
    }

    /**
     * @param base 配方 850 °C 时的 {乙烯, 丙烯, 燃料气} mB
     * @return 该温度下的 {乙烯, 丙烯, 燃料气} mB，总量不变
     */
    public static long[] split(long[] base, double celsius) {
        long total = base[0] + base[1] + base[2];
        long e = Math.round(base[0] * ethylene(celsius));
        long p = Math.round(base[1] * propylene(celsius));
        if (e + p > total) p = total - e;
        return new long[]{e, p, total - e - p};
    }
}
