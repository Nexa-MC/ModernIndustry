package io.github.muxue1230.mi.machines.env;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

/**
 * 安全阀泄放的排放记账：泄放的流体按 {@link Pollutants} 的每 1000 mB 污染点计入所在区块，
 * 与烟囱/排污口同一套数值。泄放口不接水体，水体那一项落到土壤上（同不临水的排污口）。
 * 不足 1 点的零头留到下一次一起结算。
 */
public final class ReliefVent {
    private final long[] pending = new long[PollutionMath.MEDIA];

    /** 记一次泄放。@param mb 泄放量 mB */
    public void vent(ServerLevel level, BlockPos pos, Fluid fluid, long mb) {
        if (mb <= 0 || level == null) return;
        int[] f = Pollutants.INSTANCE.fluid(fluid);
        for (int m = 0; m < PollutionMath.MEDIA; m++) {
            int target = m == PollutionMath.WATER ? PollutionMath.SOIL : m;
            pending[target] += mb * f[m];
        }
        for (int m = 0; m < PollutionMath.MEDIA; m++) {
            long pts = pending[m] / 1000;
            if (pts > 0) {
                pending[m] -= pts * 1000;
                Pollution.get(level).emit(level, pos, m, pts);
            }
        }
    }
}
