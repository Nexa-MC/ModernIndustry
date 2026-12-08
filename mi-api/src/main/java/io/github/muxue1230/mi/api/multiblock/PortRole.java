package io.github.muxue1230.mi.api.multiblock;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** 端口在成型时被分配的角色（多方块框架 6.1）。 */
public enum PortRole implements StringRepresentable {
    INPUT("input"),
    OUTPUT("output"),
    BYPRODUCT("byproduct"),
    CATALYST("catalyst"),
    CONSUME("consume"),
    PRODUCE("produce"),
    LINK_IN("link_in"),
    LINK_OUT("link_out"),
    /** 数据口等不区分方向的端口。 */
    NONE("none");

    public static final StringRepresentable.EnumCodec<PortRole> CODEC = StringRepresentable.fromEnum(PortRole::values);
    private final String name;

    PortRole(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
