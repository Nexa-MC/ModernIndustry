package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.core.config.MiServerConfig;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 服务端配置（主规格 8.5，随世界保存）。加载 / 重载时把值写入 {@link MiServerConfig}，通用代码只读后者。
 * 平衡数值不放在这里，放在数据包。
 */
public final class MiNeoForgeConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue SCHEDULER_BUDGET;
    private static final ModConfigSpec.IntValue SCAN_BLOCKS;
    private static final ModConfigSpec.IntValue REVALIDATE_THRESHOLD;
    private static final ModConfigSpec.BooleanValue OVERVOLTAGE_EXPLOSION;
    private static final ModConfigSpec.DoubleValue OVERVOLTAGE_POWER;
    private static final ModConfigSpec.BooleanValue POLLUTION;
    private static final ModConfigSpec.DoubleValue POLLUTION_EMISSION;
    private static final ModConfigSpec.DoubleValue POLLUTION_DIFFUSION;
    private static final ModConfigSpec.DoubleValue DEPOSIT_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue WEAR_MULTIPLIER;
    private static final ModConfigSpec.IntValue PLC_BUDGET;
    private static final ModConfigSpec.IntValue PLC_MIN_SCAN;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("多方块框架").push("multiblock");
        SCHEDULER_BUDGET = b.comment("调度器每 tick 总预算（微秒）。超预算的结构顺延到下一 tick，产量不丢。")
                .defineInRange("schedulerBudgetMicros", 5_000, 500, 50_000);
        SCAN_BLOCKS = b.comment("分帧扫描每 tick 最多检查的方块数（空间式结构、延迟一致性校验）。")
                .defineInRange("scanBlocksPerTick", 2_048, 64, 65_536);
        REVALIDATE_THRESHOLD = b.comment("单结构一 tick 内超过此数的方块变更改为完整重验。")
                .defineInRange("revalidateFullThreshold", 64, 1, 4_096);
        b.pop();
        b.comment("电力").push("electric");
        OVERVOLTAGE_EXPLOSION = b.comment("接错电压且无保护装置时，设备损毁是否伴随爆炸。").define("overvoltageExplosion", true);
        OVERVOLTAGE_POWER = b.comment("过压爆炸威力。").defineInRange("overvoltageExplosionPower", 2.0, 0.0, 10.0);
        b.pop();
        b.comment("环境与污染").push("pollution");
        POLLUTION = b.comment("污染是否扩散到世界。关闭后废气、废水仍作为副产物输出，但不影响世界。").define("enabled", true);
        POLLUTION_EMISSION = b.comment("排放倍率。").defineInRange("emissionMultiplier", 1.0, 0.0, 100.0);
        POLLUTION_DIFFUSION = b.comment("扩散速度倍率。").defineInRange("diffusionMultiplier", 1.0, 0.0, 100.0);
        b.pop();
        b.comment("设备磨损").push("wear");
        WEAR_MULTIPLIER = b.comment("磨损倍率：1 为默认，0 为不磨损。").defineInRange("multiplier", 1.0, 0.0, 100.0);
        b.pop();
        b.comment("世界生成").push("worldgen");
        DEPOSIT_MULTIPLIER = b.comment("矿床储量倍率；0 表示无限储量。").defineInRange("depositReserveMultiplier", 1.0, 0.0, 1_000.0);
        b.pop();
        b.comment("PLC").push("plc");
        PLC_BUDGET = b.comment("每个 PLC 每扫描周期的指令预算，超出则报错停机。").defineInRange("instructionBudget", 256, 16, 65_536);
        PLC_MIN_SCAN = b.comment("最短扫描周期（tick）。").defineInRange("minScanInterval", 1, 1, 20);
        b.pop();
        SPEC = b.build();
    }

    private MiNeoForgeConfig() {}

    static void apply(ModConfig config) {
        if (config.getSpec() != SPEC) return;
        MiServerConfig.schedulerBudgetMicros = SCHEDULER_BUDGET.get();
        MiServerConfig.scanBlocksPerTick = SCAN_BLOCKS.get();
        MiServerConfig.revalidateFullThreshold = REVALIDATE_THRESHOLD.get();
        MiServerConfig.overvoltageExplosion = OVERVOLTAGE_EXPLOSION.get();
        MiServerConfig.overvoltageExplosionPower = OVERVOLTAGE_POWER.get().floatValue();
        MiServerConfig.pollutionEnabled = POLLUTION.get();
        MiServerConfig.pollutionEmissionMultiplier = POLLUTION_EMISSION.get();
        MiServerConfig.pollutionDiffusionMultiplier = POLLUTION_DIFFUSION.get();
        MiServerConfig.depositReserveMultiplier = DEPOSIT_MULTIPLIER.get();
        MiServerConfig.wearMultiplier = WEAR_MULTIPLIER.get();
        MiServerConfig.plcInstructionBudget = PLC_BUDGET.get();
        MiServerConfig.plcMinScanInterval = PLC_MIN_SCAN.get();
    }
}
