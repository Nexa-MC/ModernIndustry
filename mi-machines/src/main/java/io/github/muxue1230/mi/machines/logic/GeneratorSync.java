package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.core.machine.WearState;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.machines.power.GridSync;
import io.github.muxue1230.mi.machines.power.PhaseSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Locale;

/**
 * 同步发电机的同期状态（汽轮机、燃气轮机共用，主规格 4.6）。
 * <ul>
 *   <li>频率 = 额定频率 × 转速 / 额定转速；并入系统后跟随参考电源；</li>
 *   <li>PLC 可写转速设定 SETPOINT_RPM（额定 ±5%）和励磁 EXCITATION（%，90–110），用来手动同期；</li>
 *   <li>非同期合闸：有发电机保护（贴在发电机出线口旁）就跳闸停机 30 秒、发电机 −5%；
 *       没有就按相角差受损（10–30°：发电机 −20%、原动机 −10%；30–90°：发电机损毁、原动机 −50%；90–180°：都损毁）；
 *       相角在 10° 以内只是频率或电压超限：发电机 −5%。</li>
 *   <li>发电机损毁后不发电，手持 8 个铜线圈右键控制器更换绕组。</li>
 * </ul>
 */
public final class GeneratorSync {
    public static final int LOCKOUT_TICKS = 600;
    public static final int COILS_TO_REPAIR = 8;

    private final double ratedRpm;
    private final PhaseSource.State phase = new PhaseSource.State(50);
    private final WearState generator = new WearState("generator", 1000);
    private double setpointRpm;
    private double excitation = 100;
    private double rpm;
    private double reversePowerW;
    private int lockout;
    private boolean protection;
    private long lockedAt = Long.MIN_VALUE / 2;

    public GeneratorSync(double ratedRpm) {
        this.ratedRpm = ratedRpm;
        this.setpointRpm = ratedRpm;
    }

    /** 每次设施 tick 调用：更新转速、频率、保护和闭锁。 */
    public void tick(ServerLevel level, List<EnergyPortBlockEntity> electric, double rpm, int step) {
        this.rpm = rpm;
        long now = level.getGameTime();
        // 最近 1 秒内被参考电源锁定的，频率跟系统走；否则按自己的转速
        if (now - lockedAt > 20) phase.setFrequency(GridSync.ratedFrequency(level) * rpm / ratedRpm, now);
        protection = false;
        for (EnergyPortBlockEntity p : electric) if (GridSync.hasGeneratorProtection(level, p.getBlockPos())) protection = true;
        if (lockout > 0) lockout = Math.max(0, lockout - step);
    }

    /** 最近 1 秒内被锁到同步系统上（已并网，且不是系统的参考电源）。 */
    public boolean gridLocked(long now) {
        return now - lockedAt <= 20;
    }

    public boolean hasProtection() {
        return protection;
    }

    /** 逆功率保护动作：跳闸，闭锁 30 秒。 */
    public void reversePowerTrip() {
        lockout = LOCKOUT_TICKS;
        reversePowerW = 0;
    }

    /**
     * 逆功率（没有保护）：被电网倒拖，向电网要 deficit J 维持同步转速。
     * @return 电网上次送来的 J
     */
    public long motor(List<EnergyPortBlockEntity> electric, double deficit, double seconds) {
        long got = 0;
        for (EnergyPortBlockEntity p : electric) got += p.takeMotoring();
        long each = electric.isEmpty() ? 0 : Math.round(deficit / electric.size());
        for (EnergyPortBlockEntity p : electric) p.setMotoring(each);
        reversePowerW = got / Math.max(0.05, seconds);
        return got;
    }

    /** 不再被倒拖：清掉吸电要求。 */
    public void stopMotoring(List<EnergyPortBlockEntity> electric) {
        for (EnergyPortBlockEntity p : electric) {
            p.setMotoring(0);
            p.takeMotoring();
        }
        reversePowerW = 0;
    }

    public double reversePowerW() {
        return reversePowerW;
    }

    public boolean canGenerate() {
        return lockout <= 0 && !generator.isWornOut();
    }

    public boolean lockedOut() {
        return lockout > 0;
    }

    public WearState generator() {
        return generator;
    }

    public double setpointRpm() {
        return setpointRpm;
    }

    public double frequency() {
        return phase.frequency();
    }

    public double phase(long now) {
        return phase.phase(now);
    }

    public double voltage() {
        return excitation / 100.0 * Math.min(1, rpm / ratedRpm);
    }

    public void lockTo(PhaseSource ref, long now) {
        phase.set(ref.phase(now), ref.frequency(now), now);
        lockedAt = now;
    }

    /** @param emergencyStop 原动机紧急停机 @param primeMover 原动机叶片 */
    public void unsynchronizedClose(double phaseDiff, Runnable emergencyStop, WearState primeMover) {
        if (protection) {
            generator.damageFraction(0.05);
            lockout = LOCKOUT_TICKS;
            emergencyStop.run();
            return;
        }
        if (phaseDiff <= GridSync.MAX_PHASE) {
            generator.damageFraction(0.05);
        } else if (phaseDiff <= 30) {
            generator.damageFraction(0.20);
            primeMover.damageFraction(0.10);
        } else if (phaseDiff <= 90) {
            generator.damageFraction(1);
            primeMover.damageFraction(0.50);
        } else {
            generator.damageFraction(1);
            primeMover.damageFraction(1);
        }
    }

    public boolean write(String field, double value) {
        switch (field) {
            case "SETPOINT_RPM" -> setpointRpm = Math.clamp(value, ratedRpm * 0.95, ratedRpm * 1.05);
            case "EXCITATION" -> excitation = Math.clamp(value, 90, 110);
            default -> {
                return false;
            }
        }
        return true;
    }

    public boolean repair(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        if (!stack.is(io.github.muxue1230.mi.machines.MiBlocks.COPPER_COIL.get().asItem()) || generator.damage() == 0) return false;
        if (!player.getAbilities().instabuild) {
            if (stack.getCount() < COILS_TO_REPAIR) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("mi.generator.coils_needed", COILS_TO_REPAIR), true);
                return false;
            }
            stack.shrink(COILS_TO_REPAIR);
        }
        generator.repair();
        return true;
    }

    public void writeDataPoints(DataPointSink sink) {
        sink.put("frequency", Double.parseDouble(String.format(Locale.ROOT, "%.2f", phase.frequency())));
        sink.put("setpoint_rpm", Math.round(setpointRpm));
        sink.put("excitation", Math.round(excitation));
        if (lockout > 0) sink.put("protection_lockout", lockout / 20);
        if (reversePowerW > 0) sink.put("reverse_power_kw", Math.round(reversePowerW / 100) / 10.0);
        generator.writeDataPoints(sink);
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        phase.save(t);
        CompoundTag g = new CompoundTag();
        generator.save(g);
        t.put("generator", g);
        t.putDouble("setpoint", setpointRpm);
        t.putDouble("excitation", excitation);
        t.putInt("lockout", lockout);
        tag.put("sync", t);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("sync")) return;
        CompoundTag t = tag.getCompound("sync");
        phase.load(t);
        generator.load(t.getCompound("generator"));
        setpointRpm = t.contains("setpoint") ? t.getDouble("setpoint") : ratedRpm;
        excitation = t.contains("excitation") ? t.getDouble("excitation") : 100;
        lockout = t.getInt("lockout");
    }
}
