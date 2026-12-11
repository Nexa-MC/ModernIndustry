package io.github.muxue1230.mi.api.energy;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.ApiStatus;

/**
 * 电流类型（主规格 4.6）。电网的类型由所接电源决定（{@link #AC} / {@link #DC}，没有电源时未定）；
 * 设备的类型说明它要接哪种电，{@link #ANY} 表示交直流通用（电阻加热、照明、信息设备的电源模块）。
 */
@ApiStatus.Experimental
public enum CurrentType implements StringRepresentable {
    AC("ac"),
    DC("dc"),
    ANY("any");

    public static final Codec<CurrentType> CODEC = StringRepresentable.fromEnum(CurrentType::values);

    private final String name;

    CurrentType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** 这种设备能不能接在 grid 类型的电网上（grid 为 null 表示电网类型未定，总是可以）。 */
    public boolean compatibleWith(CurrentType grid) {
        return this == ANY || grid == null || grid == ANY || grid == this;
    }

    public static CurrentType byName(String name, CurrentType fallback) {
        for (CurrentType t : values()) if (t.name.equals(name)) return t;
        return fallback;
    }
}
