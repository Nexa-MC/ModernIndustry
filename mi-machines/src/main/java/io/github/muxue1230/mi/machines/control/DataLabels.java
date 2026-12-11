package io.github.muxue1230.mi.machines.control;

import io.github.muxue1230.mi.api.control.DataLabeled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** 用命名牌给信息网络设备起名（PLC 按这个名字寻址）。 */
public final class DataLabels {
    private DataLabels() {}

    /** 手持改过名的命名牌右键：设标签。@return 是否处理了 */
    public static boolean nameTag(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (!stack.is(Items.NAME_TAG) || !stack.has(DataComponents.CUSTOM_NAME)) return false;
        if (!(level.getBlockEntity(pos) instanceof DataLabeled d)) return false;
        if (!level.isClientSide) {
            d.setLabel(stack.getHoverName().getString());
            DataNetwork.changed();
            player.displayClientMessage(Component.translatable("mi.data.labeled", d.label()), true);
        }
        return true;
    }

    /** 字段名是否是「启停」。 */
    public static boolean isRun(String field) {
        return field.isEmpty() || field.equals("RUN") || field.equals("ON");
    }
}
