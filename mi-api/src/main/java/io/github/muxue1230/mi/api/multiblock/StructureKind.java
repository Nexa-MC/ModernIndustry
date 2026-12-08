package io.github.muxue1230.mi.api.multiblock;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 四种结构形式（主规格 3.2）。 */
public enum StructureKind implements StringRepresentable {
    FIXED("fixed"),
    MODULAR("modular"),
    COMPOSITE("composite"),
    SPATIAL("spatial");

    public static final StringRepresentable.EnumCodec<StructureKind> CODEC = StringRepresentable.fromEnum(StructureKind::values);
    private final String name;

    StructureKind(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
