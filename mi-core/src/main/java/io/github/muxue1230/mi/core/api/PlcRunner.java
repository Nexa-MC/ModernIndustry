package io.github.muxue1230.mi.core.api;

import io.github.muxue1230.mi.api.plc.PlcCommand;
import io.github.muxue1230.mi.api.plc.PlcContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * 一条 PLC 指令调用的执行状态：每个扫描周期调用一次 {@link #scan}，直到 DONE / FAILED。
 * 固定「分帧预算、下一周期出结果」的语义，给测试用；游戏里的 PLC 本体见 mi-machines 的 control.plc。
 */
public final class PlcRunner {
    private final PlcCommand command;
    private final CompoundTag args;
    private final CompoundTag state = new CompoundTag();
    private final CompoundTag out = new CompoundTag();
    private PlcCommand.Status status = PlcCommand.Status.PENDING;
    private int scans;

    public PlcRunner(PlcCommand command, CompoundTag args) {
        this.command = command;
        this.args = args.copy();
    }

    public PlcCommand.Status status() {
        return status;
    }

    public CompoundTag result() {
        return out;
    }

    public int scans() {
        return scans;
    }

    /** 执行一个扫描周期，预算 budget 单位。 */
    public PlcCommand.Status scan(ServerLevel level, BlockPos plcPos, int budget) {
        if (status != PlcCommand.Status.PENDING) return status;
        scans++;
        int[] left = {budget};
        PlcContext ctx = new PlcContext() {
            @Override public ServerLevel level() { return level; }
            @Override public BlockPos plcPos() { return plcPos; }
            @Override public long gameTime() { return level.getGameTime(); }
            @Override public int budget() { return left[0]; }
            @Override public boolean spend(int units) {
                if (units > left[0]) return false;
                left[0] -= units;
                return true;
            }
            @Override public CompoundTag state() { return state; }
        };
        status = command.execute(ctx, args, out);
        if (status != PlcCommand.Status.PENDING) {
            for (String k : state.getAllKeys().toArray(String[]::new)) state.remove(k);
        }
        return status;
    }
}
