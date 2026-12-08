package io.github.muxue1230.mi.energy;

/**
 * 机械传动网络（主规格 4.3）：同一传动轴网络视为刚体，整体共享转速。
 * P = τ × ω；过载时转速下降，扭矩不足则停转。
 *
 * @param rpm    转速
 * @param torque 扭矩 N·m
 */
public record MechanicalState(double rpm, double torque) {
    public static final MechanicalState STOPPED = new MechanicalState(0, 0);

    /** 功率 W。 */
    public double power() {
        return torque * rpm * 2 * Math.PI / 60.0;
    }

    /**
     * 刚体网络的稳态求解：电源给出额定转速和最大扭矩，负载给出所需扭矩。
     * 负载扭矩不超过电源扭矩时保持额定转速；超过时按功率守恒降速，低于 stallRatio 视为停转。
     */
    public static MechanicalState solve(double sourceRpm, double sourceMaxTorque, double loadTorque, double stallRatio) {
        if (sourceRpm <= 0 || sourceMaxTorque <= 0) return STOPPED;
        if (loadTorque <= sourceMaxTorque) return new MechanicalState(sourceRpm, loadTorque);
        double rpm = sourceRpm * sourceMaxTorque / loadTorque;
        if (rpm < sourceRpm * stallRatio) return STOPPED;
        return new MechanicalState(rpm, loadTorque);
    }
}
