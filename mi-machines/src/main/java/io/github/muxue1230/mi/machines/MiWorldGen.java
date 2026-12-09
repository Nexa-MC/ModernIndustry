package io.github.muxue1230.mi.machines;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.machines.world.DepositFeature;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.Registrar;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;

/** 世界生成：矿床特征（配置和放置在 data/mi/worldgen，由 tools/gen_mvp.py 生成）。 */
public final class MiWorldGen {
    private static final Registrar<Feature<?>> FEATURES = MiPlatform.get().registrar(Registries.FEATURE, MiConstants.MOD_ID);
    public static final RegistryRef<DepositFeature> DEPOSIT = FEATURES.register("deposit", DepositFeature::new);

    private MiWorldGen() {}

    public static void init() {
    }
}
