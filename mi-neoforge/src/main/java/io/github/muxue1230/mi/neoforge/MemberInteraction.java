package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.core.gui.GuiDevices;
import io.github.muxue1230.mi.logistics.port.PortBlockEntity;
import io.github.muxue1230.mi.multiblock.block.ControllerBlock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.world.StructureInstance;
import io.github.muxue1230.mi.multiblock.world.StructureWorld;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 右键已成型多方块的任意成员 = 右键它的控制器：
 * <ul>
 *   <li>空手右键：打开设施控制面板；</li>
 *   <li>潜行空手右键：端口打开端口自己的界面，其他成员在聊天栏报状态（与潜行右键控制器相同）；</li>
 *   <li>手持物品：只有控制器认得的物品（耗损部件的替换件等）被拦下热替换，其余照常（放方块、用工具）。</li>
 * </ul>
 * 未成型的方块不受影响。
 */
public final class MemberInteraction {
    private MemberInteraction() {}

    static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !(e.getLevel() instanceof ServerLevel level)) return;
        if (handle(level, player, e.getPos(), e.getHand(), e.getItemStack())) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    /** @return true = 已处理，原本的方块交互不再进行 */
    public static boolean handle(ServerLevel level, ServerPlayer player, BlockPos pos, InteractionHand hand, ItemStack stack) {
        if (level.getBlockState(pos).getBlock() instanceof ControllerBlock) return false;
        StructureWorld world = StructureWorlds.getIfPresent(level);
        if (world == null) return false;
        StructureInstance inst = world.structureAt(pos);
        if (inst == null) return false;
        ControllerBlockEntity be = inst.controller();
        if (be == null || be.isRemoved()) return false;
        if (!stack.isEmpty()) {
            return !player.isShiftKeyDown() && be.useItem(player, stack);
        }
        // 空手：只处理一次（副手空手的第二次事件忽略）
        if (hand != InteractionHand.MAIN_HAND) return false;
        if (player.isShiftKeyDown()) {
            if (level.getBlockEntity(pos) instanceof PortBlockEntity port) {
                if (!GuiDevices.open(player, port)) player.displayClientMessage(port.describe(), false);
            } else {
                be.reportStatus(player);
            }
        } else if (ControllerBlockEntity.menuOpener != null) {
            ControllerBlockEntity.menuOpener.accept(player, be);
        } else {
            be.reportStatus(player);
        }
        return true;
    }
}
