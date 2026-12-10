package io.github.muxue1230.mi.core.machine;

import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.MachineStatus;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * 统一机器状态机（主规格 8.1）：关闭 / 空闲 / 运行 / 阻塞 / 故障，每个状态带原因码。
 * 单方块设备与多方块设施共用；状态和原因码都作为数据点公开。
 * <p>
 * 规则：
 * <ul>
 *   <li>OFF 只能由 {@link #turnOn()} 离开；关机期间业务逻辑的 running/idle/blocked 调用被忽略。</li>
 *   <li>FAULT 只能由 {@link #clearFault()}（维修、重新成型）离开；故障期间不会被 running/idle/blocked 覆盖。</li>
 *   <li>故障锁存：故障中关机，故障原因码记下来，再开机回到 FAULT 而不是 IDLE；关机期间发生的故障同样锁存。
 *       关机不能绕过维修。锁存的故障只有 {@link #clearFault()} 能清除。</li>
 * </ul>
 */
public final class MachineStateMachine {
    @FunctionalInterface
    public interface Listener {
        void onChange(MachineStatus oldStatus, MachineStatus newStatus, ReasonCode reason);
    }

    private MachineStatus status = MachineStatus.IDLE;
    private ReasonCode reason = ReasonCode.NONE;
    private long statusSince;
    /** 关机期间锁存的故障原因码；null 为没有。 */
    private ReasonCode latchedFault;
    private Listener listener = (o, n, r) -> {};

    public MachineStatus status() {
        return status;
    }

    public ReasonCode reason() {
        return reason;
    }

    public long statusSince() {
        return statusSince;
    }

    public void setListener(Listener listener) {
        this.listener = Objects.requireNonNull(listener);
    }

    public boolean running(long gameTime) {
        return transition(MachineStatus.RUNNING, ReasonCode.NONE, gameTime, false);
    }

    public boolean idle(long gameTime) {
        return transition(MachineStatus.IDLE, ReasonCode.NO_RECIPE, gameTime, false);
    }

    public boolean blocked(ReasonCode why, long gameTime) {
        return transition(MachineStatus.BLOCKED, why, gameTime, false);
    }

    public boolean fault(ReasonCode why, long gameTime) {
        if (status == MachineStatus.OFF) {
            if (why.equals(latchedFault)) return false;
            latchedFault = why;
            return true;
        }
        return transition(MachineStatus.FAULT, why, gameTime, true);
    }

    public boolean turnOff(ReasonCode why, long gameTime) {
        if (status == MachineStatus.FAULT) latchedFault = reason;
        return transition(MachineStatus.OFF, why, gameTime, true);
    }

    public boolean turnOn(long gameTime) {
        if (status != MachineStatus.OFF) return false;
        if (latchedFault != null) {
            ReasonCode why = latchedFault;
            latchedFault = null;
            return transition(MachineStatus.FAULT, why, gameTime, true);
        }
        return transition(MachineStatus.IDLE, ReasonCode.NONE, gameTime, true);
    }

    /** 清除故障（维修、重新成型）：故障中回到 IDLE；关机中只清掉锁存的故障，保持关机。 */
    public boolean clearFault(long gameTime) {
        if (status == MachineStatus.OFF && latchedFault != null) {
            latchedFault = null;
            return true;
        }
        if (status != MachineStatus.FAULT) return false;
        return transition(MachineStatus.IDLE, ReasonCode.NONE, gameTime, true);
    }

    /** 关机期间锁存的故障；没有返回 null。 */
    public ReasonCode latchedFault() {
        return latchedFault;
    }

    private boolean transition(MachineStatus next, ReasonCode why, long gameTime, boolean forced) {
        if (!forced && (status == MachineStatus.OFF || status == MachineStatus.FAULT)) return false;
        if (status == next && reason.equals(why)) return false;
        MachineStatus old = status;
        status = next;
        reason = why;
        if (old != next) statusSince = gameTime;
        listener.onChange(old, next, why);
        return true;
    }

    public void writeDataPoints(DataPointSink sink) {
        sink.put("status", status.getSerializedName());
        sink.put("reason", reason.id().toString());
        sink.put("running", status == MachineStatus.RUNNING);
        sink.put("fault", status == MachineStatus.FAULT || latchedFault != null);
        if (latchedFault != null) sink.put("latched_fault", latchedFault.id().toString());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("status", status.getSerializedName());
        tag.putString("reason", reason.id().toString());
        tag.putLong("since", statusSince);
        if (latchedFault != null) tag.putString("latched_fault", latchedFault.id().toString());
        return tag;
    }

    public void load(CompoundTag tag) {
        MachineStatus loaded = MachineStatus.CODEC.byName(tag.getString("status"));
        status = loaded != null ? loaded : MachineStatus.IDLE;
        ResourceLocation r = ResourceLocation.tryParse(tag.getString("reason"));
        reason = r != null ? new ReasonCode(r) : ReasonCode.NONE;
        statusSince = tag.getLong("since");
        ResourceLocation lf = tag.contains("latched_fault") ? ResourceLocation.tryParse(tag.getString("latched_fault")) : null;
        latchedFault = lf != null ? new ReasonCode(lf) : null;
    }
}
