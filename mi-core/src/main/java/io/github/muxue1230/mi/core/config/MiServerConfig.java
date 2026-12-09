package io.github.muxue1230.mi.core.config;

/**
 * 服务端配置的运行时值（主规格 8.5）。平台实现负责把加载器的配置文件绑定到这些字段；
 * 通用代码只读这里，不接触 ModConfigSpec。平衡数值不放在配置里，而是放在数据包。
 */
public final class MiServerConfig {
    /** 多方块调度器每 tick 的总预算（微秒），默认 5 ms。超预算的结构顺延到下一 tick 并累加 dt。 */
    public static volatile int schedulerBudgetMicros = 5_000;
    /** 分帧扫描（空间式泛洪、延迟一致性校验）每 tick 最多检查的方块数。 */
    public static volatile int scanBlocksPerTick = 2_048;
    /** 单结构一 tick 内超过此数的方块变更改为完整重验。 */
    public static volatile int revalidateFullThreshold = 64;
    /** 接错电压且无保护装置时，设备损毁是否伴随爆炸。 */
    public static volatile boolean overvoltageExplosion = true;
    public static volatile float overvoltageExplosionPower = 2.0f;
    /** 设备磨损倍率；0 = 不磨损。 */
    public static volatile double wearMultiplier = 1.0;
    /** 污染是否启用（扩散到世界）。 */
    public static volatile boolean pollutionEnabled = true;
    public static volatile double pollutionEmissionMultiplier = 1.0;
    public static volatile double pollutionDiffusionMultiplier = 1.0;
    /** 矿床储量倍率；<= 0 表示无限储量。 */
    public static volatile double depositReserveMultiplier = 1.0;
    /** PLC 每扫描周期的指令预算、最短扫描周期（tick）。 */
    public static volatile int plcInstructionBudget = 256;
    public static volatile int plcMinScanInterval = 1;

    private MiServerConfig() {}

    public static boolean infiniteDeposits() {
        return depositReserveMultiplier <= 0;
    }
}
