package io.github.muxue1230.mi.api.material;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * 纯度等级：离散四级（主规格 2.1）。存放在物品数据组件 {@code mi:purity} 中，同等级才能堆叠。
 * 离散而非连续，是为了保证可堆叠、仓储可统计、PLC 可按等级判断。
 */
public enum PurityGrade implements StringRepresentable {
    /** 粗制 ≥ 90%：直接冶炼、回收重熔。 */
    CRUDE("crude", 0.90),
    /** 工业级 ≥ 98%：精炼、转炉。 */
    INDUSTRIAL("industrial", 0.98),
    /** 高纯 ≥ 99.9%：电解精炼、区域熔炼。 */
    HIGH("high", 0.999),
    /** 电子级 ≥ 99.9999%：西门子法、多次区熔（T4）。 */
    ELECTRONIC("electronic", 0.999999);

    public static final StringRepresentable.EnumCodec<PurityGrade> CODEC = StringRepresentable.fromEnum(PurityGrade::values);
    public static final StreamCodec<ByteBuf, PurityGrade> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], PurityGrade::ordinal);

    private final String serializedName;
    private final double minimumFraction;

    PurityGrade(String serializedName, double minimumFraction) {
        this.serializedName = serializedName;
        this.minimumFraction = minimumFraction;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public double minimumFraction() {
        return minimumFraction;
    }

    public boolean atLeast(PurityGrade other) {
        return ordinal() >= other.ordinal();
    }

    public static PurityGrade min(PurityGrade a, PurityGrade b) {
        return a.ordinal() <= b.ordinal() ? a : b;
    }

    public String translationKey() {
        return "mi.purity." + serializedName;
    }
}
