package io.github.muxue1230.mi.machines.env;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;

/** 土壤改良剂（主规格 8.9 治理）：对泥土、草方块、耕地、泥巴用一次，所在区块土壤污染减 3000 点。 */
public class SoilConditionerItem extends Item {
    public static final int POINTS = 3_000;

    public SoilConditionerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        var state = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (!state.is(BlockTags.DIRT) && !state.is(Blocks.FARMLAND) && !state.is(Blocks.MUD)) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof ServerLevel sl) {
            Pollution p = Pollution.get(sl);
            if (p.read(ctx.getClickedPos(), PollutionMath.SOIL) <= 0) {
                if (ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.translatable("mi.env.soil_clean"), true);
                return InteractionResult.CONSUME;
            }
            p.reduce(ctx.getClickedPos(), PollutionMath.SOIL, POINTS);
            sl.playSound(null, ctx.getClickedPos(), SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1f, 1f);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, ctx.getClickedPos().getX() + 0.5,
                    ctx.getClickedPos().getY() + 1.0, ctx.getClickedPos().getZ() + 0.5, 8, 0.4, 0.2, 0.4, 0);
            if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
}
