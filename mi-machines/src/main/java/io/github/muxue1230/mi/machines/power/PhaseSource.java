package io.github.muxue1230.mi.machines.power;

/**
 * 交流构网电源的相位（主规格 4.6 同期并网）：同步发电机、构网型逆变器；变电站把高压侧的相位转给低压侧。
 * 不模拟波形：相位按 θ(t) = θ₀ + 360°·f·(t − t₀)/20 由游戏刻解析算出，频率变化时重新取锚点。
 */
public interface PhaseSource {
    /** 频率 Hz。 */
    double frequency(long gameTime);

    /** 相位角，度，[0, 360)。 */
    double phase(long gameTime);

    /** 端电压，标幺值（1 = 额定）。 */
    double voltage(long gameTime);

    /** 额定功率 W：两个系统合闸时，小的一方算并入的一方。 */
    long ratedPower();

    /** 并入同一系统：跟随参考电源的频率和相位。 */
    void lockTo(PhaseSource reference, long gameTime);

    /** 实际决定相位的电源（变电站返回它所接高压侧的电源；找不到时 null）。 */
    default @org.jetbrains.annotations.Nullable PhaseSource root() {
        return this;
    }

    /**
     * 非同期合闸（主规格 4.6）：本电源是并入的一方。
     * @param phaseDiff 合闸瞬间的相角差，度（0–180）
     */
    default void unsynchronizedClose(net.minecraft.server.level.ServerLevel level, double phaseDiff) {}

    /** 可重新取锚点的相位状态。 */
    final class State {
        private double theta0;
        private long t0;
        private double f;

        public State(double f) {
            this.f = f;
        }

        public double frequency() {
            return f;
        }

        public double phase(long now) {
            double p = theta0 + 360.0 * f * (now - t0) / 20.0;
            p %= 360;
            return p < 0 ? p + 360 : p;
        }

        /** 改频率：先把当前相位记成新锚点。 */
        public void setFrequency(double hz, long now) {
            if (Math.abs(hz - f) < 1e-6) return;
            theta0 = phase(now);
            t0 = now;
            f = hz;
        }

        public void set(double phase, double hz, long now) {
            theta0 = phase;
            t0 = now;
            f = hz;
        }

        public void shift(double degrees, long now) {
            theta0 = phase(now) + degrees;
            t0 = now;
        }

        public void save(net.minecraft.nbt.CompoundTag tag) {
            tag.putDouble("theta0", theta0);
            tag.putLong("t0", t0);
            tag.putDouble("f", f);
        }

        public void load(net.minecraft.nbt.CompoundTag tag) {
            if (!tag.contains("f")) return;
            theta0 = tag.getDouble("theta0");
            t0 = tag.getLong("t0");
            f = tag.getDouble("f");
        }
    }
}
