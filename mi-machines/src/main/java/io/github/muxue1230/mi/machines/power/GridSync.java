package io.github.muxue1230.mi.machines.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 同期并网（主规格 4.6）。
 * <ul>
 *   <li>额定频率：游戏规则 miGridFrequency（创建世界时在「游戏规则」里设，50 或 60，默认 50）；</li>
 *   <li>合闸条件：相角差 ±10°、频率差 ±0.2 Hz、电压差 ±5%；</li>
 *   <li>同期继电器贴在断路器旁：条件不满足时拒绝合闸；</li>
 *   <li>不满足条件仍然合上（或用电缆直接接通两个带电的交流系统）：并入一方的发电机按相角差受损，
 *       发电机保护贴在发电机出线口旁时改为跳闸停机。</li>
 * </ul>
 */
public final class GridSync {
    private GridSync() {}

    /** 游戏规则 miGridFrequency；由平台层注册（原版的 IntegerValue.create 不公开）。没注册时按 50 Hz。 */
    public static GameRules.@Nullable Key<GameRules.IntegerValue> FREQUENCY_RULE;

    public static final double MAX_PHASE = 10, MAX_FREQ = 0.2, MAX_VOLT = 0.05;

    /** 本世界的额定频率 Hz（50 或 60）。 */
    public static int ratedFrequency(ServerLevel level) {
        return FREQUENCY_RULE != null && level.getGameRules().getInt(FREQUENCY_RULE) == 60 ? 60 : 50;
    }

    /** 两个系统之间的同期量。phase 为 b 相对 a 的相角差（−180–180°），frequency、voltage 为 b − a。 */
    public record Check(double phase, double frequency, double voltage) {
        public boolean ok() {
            return Math.abs(phase) <= MAX_PHASE && Math.abs(frequency) <= MAX_FREQ && Math.abs(voltage) <= MAX_VOLT;
        }
    }

    public static Check check(PhaseSource a, PhaseSource b, long now) {
        double d = b.phase(now) - a.phase(now);
        d = ((d + 180) % 360 + 360) % 360 - 180;
        return new Check(d, b.frequency(now) - a.frequency(now), b.voltage(now) - a.voltage(now));
    }

    /** pos 周围（贴着的、能接通的电线）各个电网的相位参考，去掉同一系统的重复。 */
    public static List<PhaseSource> sidesAround(ServerLevel level, BlockPos pos) {
        List<PhaseSource> out = new ArrayList<>();
        LineNetworks nets = LineNetworks.get(level);
        BlockState self = level.getBlockState(pos);
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof LineBlock line) || line.tier() == null || !line.connects(s, d.getOpposite())) continue;
            if (self.getBlock() instanceof LineBlock own && own.tier() != line.tier()) continue;
            // 只看已有（求解过）的网络：新建的网络还没有相位参考，而且放一长串电缆时每格都重建会是 O(n²)
            LineNetworks.Net net = nets.cachedNetAt(p);
            if (net == null || net.reference() == null) continue;
            PhaseSource r = net.reference().root();
            if (r != null && !out.contains(r)) out.add(r);
        }
        return out;
    }

    /** 两侧的同期量；不足两个系统时 null。 */
    public static @Nullable Check across(ServerLevel level, BlockPos pos) {
        List<PhaseSource> s = sidesAround(level, pos);
        if (s.size() < 2) return null;
        return check(s.get(0), s.get(1), level.getGameTime());
    }

    /**
     * 两个以上带电的交流系统将在 pos 处接通（合闸或放电缆）。满足条件什么都不做；不满足则并入的一方（额定功率小的）受损。
     * @return 同期量（只有一个系统时 null）
     */
    public static @Nullable Check close(ServerLevel level, BlockPos pos) {
        List<PhaseSource> s = sidesAround(level, pos);
        if (s.size() < 2) return null;
        long now = level.getGameTime();
        PhaseSource main = s.get(0);
        for (PhaseSource p : s) if (p.ratedPower() > main.ratedPower()) main = p;
        Check worst = null;
        for (PhaseSource p : s) {
            if (p == main) continue;
            Check c = check(main, p, now);
            if (worst == null || Math.abs(c.phase()) > Math.abs(worst.phase())) worst = c;
            if (!c.ok()) {
                p.unsynchronizedClose(level, Math.abs(c.phase()));
                if (Math.abs(c.phase()) > 90) burnTransformers(level, pos, p);
            }
        }
        return worst;
    }

    /** 相角差 90–180°：并入一方电网里的变电站线圈烧毁。 */
    private static void burnTransformers(ServerLevel level, BlockPos pos, PhaseSource incoming) {
        LineNetworks nets = LineNetworks.get(level);
        for (Direction d : Direction.values()) {
            LineNetworks.Net net = nets.netAt(pos.relative(d));
            if (net == null || net.reference() == null || net.reference().root() != incoming) continue;
            net.forEachEndpoint(e -> {
                if (e instanceof EnergyPortBlockEntity port && port.structureLogic() instanceof TransformerDamageable t) t.burnCoils(level);
            });
        }
    }

    /** 能被非同期合闸烧掉线圈的设施（变电站）。 */
    public interface TransformerDamageable {
        void burnCoils(ServerLevel level);
    }

    /** 断路器旁有同期继电器。 */
    public static boolean hasSyncRelay(ServerLevel level, BlockPos breaker) {
        for (Direction d : Direction.values()) {
            if (level.getBlockState(breaker.relative(d)).is(io.github.muxue1230.mi.machines.MiControl.SYNC_CHECK_RELAY.get())) return true;
        }
        return false;
    }

    /** 端口旁有发电机保护。 */
    public static boolean hasGeneratorProtection(ServerLevel level, BlockPos port) {
        for (Direction d : Direction.values()) {
            if (level.getBlockState(port.relative(d)).is(io.github.muxue1230.mi.machines.MiControl.GENERATOR_PROTECTION.get())) return true;
        }
        return false;
    }
}
