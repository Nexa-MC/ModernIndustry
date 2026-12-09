package io.github.muxue1230.mi.machines.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * 矿床特征：每个区块调用一次，把落在本区块里的那部分矿体写进去（只替换石头和深板岩）。
 * 矿体由 {@link OreDeposits} 按种子决定，所以相邻区块各自生成的部分能拼成一个完整矿床。
 */
public class DepositFeature extends Feature<DepositFeature.Config> {
    public record Config(String deposit) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("deposit").forGetter(Config::deposit)).apply(i, Config::new));
    }

    public DepositFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        OreDeposits.Type type = OreDeposits.type(ctx.config().deposit());
        if (type == null) return false;
        WorldGenLevel level = ctx.level();
        long seed = level.getSeed();
        ChunkPos cp = new ChunkPos(ctx.origin());
        OreDeposits.Deposit d = OreDeposits.at(seed, type, cp.getMinBlockX(), cp.getMinBlockZ());
        if (d == null) return false;
        int r = (int) Math.ceil(d.radius()), hh = (int) Math.ceil(d.halfHeight());
        int x0 = Math.max(cp.getMinBlockX(), d.center().getX() - r), x1 = Math.min(cp.getMaxBlockX(), d.center().getX() + r);
        int z0 = Math.max(cp.getMinBlockZ(), d.center().getZ() - r), z1 = Math.min(cp.getMaxBlockZ(), d.center().getZ() + r);
        int y0 = Math.max(level.getMinBuildHeight(), d.center().getY() - hh), y1 = Math.min(level.getMaxBuildHeight() - 1, d.center().getY() + hh);
        if (x0 > x1 || z0 > z1) return false;
        BlockState ore = type.block().get().defaultBlockState();
        if (ore.hasProperty(GradedOreBlock.GRADE)) ore = ore.setValue(GradedOreBlock.GRADE, d.grade());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    double f = d.fill(x, y, z);
                    if (f <= 0 || OreDeposits.noise(seed, type.salt(), x, y, z) >= f) continue;
                    p.set(x, y, z);
                    BlockState here = level.getBlockState(p);
                    if (here.is(BlockTags.STONE_ORE_REPLACEABLES) || here.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) {
                        level.setBlock(p, ore, 2);
                        any = true;
                    }
                }
            }
        }
        return any;
    }
}
