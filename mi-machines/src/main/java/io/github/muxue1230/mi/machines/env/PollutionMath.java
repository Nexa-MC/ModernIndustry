package io.github.muxue1230.mi.machines.env;

/**
 * 区块污染的纯数值部分（主规格 8.9），不依赖游戏，单元测试直接测。
 * <ul>
 *   <li>每个区块 3 个整数：大气、水体、土壤（单位：污染点）。</li>
 *   <li>每 20 s 一轮：先按千分比自然衰减（另减 1 点，保证最终归零），再向相邻区块扩散。</li>
 *   <li>大气扩散最快并随风向偏移；水体只沿相连的水系扩散；土壤几乎不扩散、衰减最慢。</li>
 *   <li>卸载期间暂停；重新加载时按离线的轮数一次结算衰减（不结算扩散）。</li>
 * </ul>
 */
public final class PollutionMath {
    public static final int AIR = 0;
    public static final int WATER = 1;
    public static final int SOIL = 2;
    public static final int MEDIA = 3;
    /** 一轮 20 s。 */
    public static final int ROUND_TICKS = 400;
    /** 轻度、中度、重度的门槛（含）。 */
    public static final int[] LEVELS = {1_000, 4_000, 12_000};
    /** 每轮自然衰减（千分比）。 */
    public static final int[] DECAY_PERMILLE = {30, 15, 3};
    /** 每轮向每个相邻区块扩散的份额（千分比），乘服务端配置的扩散倍率。 */
    public static final int[] SPREAD_PERMILLE = {40, 30, 3};
    /** 大气额外顺风扩散的份额（千分比）。 */
    public static final int WIND_PERMILLE = 80;
    /** 单个区块单项的上限，防止溢出。 */
    public static final int MAX = 1_000_000;

    private PollutionMath() {}

    /** @return 0 无、1 轻度、2 中度、3 重度 */
    public static int level(int value) {
        int l = 0;
        for (int t : LEVELS) if (value >= t) l++;
        return l;
    }

    /** 衰减 rounds 轮后的值（加速系数 boost ≥ 1，植树、土壤改良不走这里，直接扣点）。 */
    public static int decay(int value, int medium, long rounds) {
        if (value <= 0 || rounds <= 0) return Math.max(0, value);
        double keep = 1.0 - DECAY_PERMILLE[medium] / 1000.0;
        double v = value;
        if (rounds > 2_000) return 0;
        for (long i = 0; i < rounds && v > 0; i++) v = v * keep - 1;
        return v <= 0 ? 0 : (int) Math.floor(v);
    }

    /** 一轮里从 value 流向一个邻居的量（扩散倍率 multiplier）。只在本区块比邻居高时流动，流量取差值的份额。 */
    public static int spread(int value, int neighbour, int medium, double multiplier, boolean downwind) {
        int diff = value - neighbour;
        if (diff <= 0) return 0;
        int permille = SPREAD_PERMILLE[medium] + (downwind && medium == AIR ? WIND_PERMILLE : 0);
        long n = Math.round(diff * permille * Math.max(0, multiplier) / 1000.0);
        // 每个邻居最多拿走差值的五分之一，四个邻居加起来也不会让本区块低于邻居
        return (int) Math.min(n, diff / 5);
    }

    public static int add(int value, long amount) {
        long v = (long) value + amount;
        return (int) Math.max(0, Math.min(MAX, v));
    }
}
