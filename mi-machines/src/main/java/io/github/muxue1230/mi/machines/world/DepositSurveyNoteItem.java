package io.github.muxue1230.mi.machines.world;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 矿床勘探笔记（开发规格 v1 §4.7）：废弃矿井箱子里找到的旧勘探笔记。右键读一次（读完就用掉），
 * 告诉你 {@link #RADIUS} 格内最近的主世界矿床是什么、在哪个方向、大约多远（按 50 格取整）。
 * 只给大致方向，不给坐标和品位；要精确数字用勘探仪。
 */
public class DepositSurveyNoteItem extends Item {
    public static final int RADIUS = 256;
    private static final String[] DIRS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};

    public DepositSurveyNoteItem(Properties properties) {
        super(properties);
    }

    /** 从 (dx, dz) 看过去的八方位语言键后缀（+z 是南）。 */
    public static String direction(double dx, double dz) {
        double deg = Math.toDegrees(Math.atan2(-dx, dz)); // 南 = 0°，西 = 90°，北 = 180°，东 = -90°
        int i = (int) Math.floorMod(Math.round(deg / 45.0), 8L);
        return DIRS[i];
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            OreDeposits.Deposit d = sl.dimension() == Level.OVERWORLD
                    ? OreDeposits.nearest(sl.getSeed(), player.getBlockX(), player.getBlockZ(), RADIUS) : null;
            if (d == null) {
                player.displayClientMessage(Component.translatable("mi.survey_note.none"), false);
            } else {
                double dx = d.center().getX() - player.getX(), dz = d.center().getZ() - player.getZ();
                long dist = Math.max(50, Math.round(Math.hypot(dx, dz) / 50.0) * 50);
                player.displayClientMessage(Component.translatable("mi.survey_note.found", d.type().block().get().getName(),
                        Component.translatable("mi.direction." + direction(dx, dz)), dist), false);
                stack.consume(1, player);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.mi.deposit_survey_note.hint").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
