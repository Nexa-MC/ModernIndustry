package io.github.muxue1230.mi.api.material;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 形态的物理类别：固体物品或流体。 */
public enum FormKind implements StringRepresentable {
    ITEM("item"),
    FLUID("fluid");

    public static final StringRepresentable.EnumCodec<FormKind> CODEC = StringRepresentable.fromEnum(FormKind::values);
    private final String name;

    FormKind(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
