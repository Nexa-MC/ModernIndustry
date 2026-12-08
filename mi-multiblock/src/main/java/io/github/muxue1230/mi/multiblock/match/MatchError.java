package io.github.muxue1230.mi.multiblock.match;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** 成型失败的一处错误：位置 + 期望 + 实际（客户端用全息投影标出，多方块框架 3.3）。 */
public record MatchError(BlockPos pos, Kind kind, String expected, String actual) {
    public enum Kind {
        /** 方块不符合图样。 */
        WRONG_BLOCK,
        /** 已被其他结构占用（一个方块只能属于一个结构）。 */
        OCCUPIED,
        /** 区块未加载，无法验证。 */
        UNLOADED,
        /** 端口数量超出上下限。 */
        PORT_COUNT,
        /** 必需的模块槽为空。 */
        MISSING_MODULE
    }

    public Component describe() {
        return Component.translatable("mi.multiblock.error." + kind.name().toLowerCase(java.util.Locale.ROOT),
                pos.getX(), pos.getY(), pos.getZ(), expected, actual);
    }
}
