package io.github.muxue1230.mi.core.gui;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 有界面的单方块设备（端口、电动机、装配台、机械臂……）。方块实体实现它，空手右键用 {@link GuiDevices#open} 打开通用设备界面：
 * 物品槽按 {@link #guiSlots()} 摆放，其余内容（文字、条、流体、按钮）每半秒由 {@link #writeGui} 刷新。
 */
public interface GuiDevice {
    /** 一个物品槽：容器下标与在主面板上的位置（槽左上角，16×16）。 */
    record SlotSpec(int index, int x, int y, boolean insert) {}

    default @Nullable Container guiContainer() {
        return null;
    }

    default List<SlotSpec> guiSlots() {
        return List.of();
    }

    void writeGui(GuiWriter out);

    /** 界面按钮（id 由 {@link GuiWriter#button} 给出）。@return 是否处理 */
    default boolean guiButton(ServerPlayer player, int id) {
        return false;
    }

    /** 界面文本框提交（id 由 {@link GuiWriter#editor} 给出）。@return 是否处理 */
    default boolean guiText(ServerPlayer player, int id, String text) {
        return false;
    }
}
