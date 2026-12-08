package io.github.muxue1230.mi.multiblock.block;

import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * 框架保留属性（多方块框架 4.4、7.1）：匹配器比较时忽略它们，框架自己改动时也不入复验队列。
 */
public final class MiBlockStateProperties {
    /** 已成为某个已成型结构的成员：可换成消除接缝的模型。 */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** 结构正在运行：点亮窗口、炉口等。 */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private MiBlockStateProperties() {}
}
