package io.github.muxue1230.mi.core.gui;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** 打开设备界面的入口（界面实现在设施模块里，启动时设置）。 */
public final class GuiDevices {
    private static @Nullable BiConsumer<ServerPlayer, BlockEntity> opener;

    private GuiDevices() {}

    public static void setOpener(BiConsumer<ServerPlayer, BlockEntity> o) {
        opener = o;
    }

    /** 方块右键时调用：不潜行、服务端、方块实体有界面时打开。@return 是否打开 */
    public static boolean tryOpen(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player) {
        if (player.isShiftKeyDown() || !(player instanceof ServerPlayer sp)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && open(sp, be);
    }

    /** @return 是否打开了界面（没有界面实现时返回 false，调用方照旧在聊天栏报信息） */
    public static boolean open(ServerPlayer player, BlockEntity be) {
        if (opener == null || !(be instanceof GuiDevice)) return false;
        opener.accept(player, be);
        return true;
    }
}
