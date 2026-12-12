package io.github.muxue1230.mi.api.fluid;

import io.github.muxue1230.mi.api.multiblock.StructureContext;

import java.util.Objects;

/**
 * 压力容器的爆破压强。储罐没装安全阀、进料压强超过爆破压强时爆缸。
 * <p>
 * 默认按额定耐压乘以 {@link #DEFAULT_SAFETY_FACTOR}（压力容器常用的设计安全系数）；
 * MI: Physics 加入材料强度后可以用 {@link #install} 换成按罐壁材料与壁厚推算的实现。
 *
 * @since 0.5.0
 */
@org.jetbrains.annotations.ApiStatus.Experimental
@FunctionalInterface
public interface VesselStrength {
    /** 没装 MI: Physics 时：爆破压强 = 额定耐压 × 4。 */
    double DEFAULT_SAFETY_FACTOR = 4.0;

    VesselStrength DEFAULT = (ctx, rated) -> Math.round(rated * DEFAULT_SAFETY_FACTOR);

    /**
     * @param ctx   已成型的容器结构（可以读成员方块，按罐壁材料估算强度）
     * @param rated 额定耐压，单位 Pa（{@link io.github.muxue1230.mi.api.unit.Units#bar(double)}）
     * @return 爆破压强 Pa，不应低于 rated
     */
    long burstPressure(StructureContext ctx, long rated);

    /** 当前生效的实现。 */
    static VesselStrength get() {
        return Holder.current;
    }

    /** 换成自己的实现（MI: Physics 在模组构造阶段调用）。 */
    static void install(VesselStrength strength) {
        Holder.current = Objects.requireNonNull(strength);
    }

    /** 内部：保存当前实现。 */
    final class Holder {
        private static volatile VesselStrength current = DEFAULT;

        private Holder() {}
    }
}
