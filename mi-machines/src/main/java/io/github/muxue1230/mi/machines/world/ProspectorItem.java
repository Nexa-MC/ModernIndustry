package io.github.muxue1230.mi.machines.world;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * 勘探仪（主规格 8.8）：右键探测周围 8 个区块范围内最近的地下油藏（方位、储量、剩余量），
 * 以及 64 格内最近的固体矿床（矿种、品位、中心坐标与深度、估算矿石数）。
 */
public class ProspectorItem extends Item {
    public static final int RADIUS = 8;
    public static final int ORE_RADIUS = 64;

    public ProspectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            ChunkPos here = player.chunkPosition();
            OilReservoirs.Reservoir r = OilReservoirs.nearest(sl, here, RADIUS);
            if (r == null) {
                player.displayClientMessage(Component.translatable("mi.prospector.none", RADIUS), false);
            } else if (r.chunk().equals(here)) {
                player.displayClientMessage(Component.translatable("mi.prospector.here", r.remaining() / 1000, r.reserve() / 1000), false);
            } else {
                int bx = r.chunk().getMiddleBlockX(), bz = r.chunk().getMiddleBlockZ();
                player.displayClientMessage(Component.translatable("mi.prospector.near", bx, bz,
                        (int) Math.round(Math.sqrt(player.distanceToSqr(bx, player.getY(), bz))), r.remaining() / 1000), false);
            }
            OreDeposits.Deposit d = OreDeposits.nearest(sl.getSeed(), player.getBlockX(), player.getBlockZ(), ORE_RADIUS,
                    sl.dimension() == Level.NETHER ? OreDeposits.Host.NETHER
                            : sl.dimension() == Level.END ? OreDeposits.Host.END : OreDeposits.Host.OVERWORLD);
            if (d == null) {
                player.displayClientMessage(Component.translatable("mi.prospector.ore.none", ORE_RADIUS), false);
            } else {
                player.displayClientMessage(Component.translatable("mi.prospector.ore",
                        d.type().block().get().getName(), Component.translatable("mi.grade." + d.grade()),
                        d.center().getX(), d.center().getY(), d.center().getZ(),
                        (int) Math.round(Math.hypot(d.center().getX() - player.getX(), d.center().getZ() - player.getZ())),
                        d.estimatedBlocks()), false);
            }
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
