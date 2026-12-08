package io.github.muxue1230.mi.api.energy;

import com.mojang.serialization.Codec;
import io.github.muxue1230.mi.api.unit.Units;
import net.minecraft.util.StringRepresentable;

/** 电压等级（主规格 4.2）：显示用真实单位，内部为枚举。 */
public enum VoltageTier implements StringRepresentable {
    LV("lv", 400, 32 * Units.KW),
    MV("mv", 10_000, Units.MW),
    HV("hv", 110_000, 20 * Units.MW),
    EHV("ehv", 500_000, 200 * Units.MW),
    UHV("uhv", 1_000_000, 1_000 * Units.MW);

    public static final StringRepresentable.EnumCodec<VoltageTier> CODEC = StringRepresentable.fromEnum(VoltageTier::values);

    private final String name;
    private final long ratedVoltage;
    private final long lineCapacity;

    VoltageTier(String name, long ratedVoltage, long lineCapacity) {
        this.name = name;
        this.ratedVoltage = ratedVoltage;
        this.lineCapacity = lineCapacity;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** 额定电压 V。 */
    public long ratedVoltage() {
        return ratedVoltage;
    }

    /** 单回路传输上限 W。 */
    public long lineCapacity() {
        return lineCapacity;
    }
}
