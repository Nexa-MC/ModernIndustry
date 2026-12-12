package io.github.muxue1230.mi.multiblock.item;

import io.github.muxue1230.mi.multiblock.block.ControllerBlock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.blueprint.BlueprintPayload;
import io.github.muxue1230.mi.multiblock.blueprint.BlueprintPlan;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工程蓝图（框架规格 7.2）：右键控制器投影整个结构，缺的格子显示成小号的虚影方块，放错的格子画红框
 * （准星对准时动作栏写出应放什么、现在是什么）。右键空气逐层切换，潜行右键空气关闭投影。
 */
public class BlueprintItem extends Item {
    private record Projection(ResourceKey<Level> dimension, BlockPos controller, int layer) {}

    private static final Map<UUID, Projection> ACTIVE = new ConcurrentHashMap<>();
    static final int REFRESH = 10;

    public BlueprintItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!(level.getBlockState(ctx.getClickedPos()).getBlock() instanceof ControllerBlock)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) {
            ACTIVE.put(sp.getUUID(), new Projection(level.dimension(), ctx.getClickedPos().immutable(), -1));
            send(sp, true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.pass(stack);
        Projection p = ACTIVE.get(sp.getUUID());
        if (p == null) return InteractionResultHolder.pass(stack);
        if (sp.isSecondaryUseActive()) {
            ACTIVE.remove(sp.getUUID());
            MiPlatform.get().sendToPlayer(sp, BlueprintPayload.clear());
            sp.displayClientMessage(Component.translatable("mi.blueprint.cleared"), true);
            return InteractionResultHolder.consume(stack);
        }
        // 逐层：全部 → 最底层 → … → 最顶层 → 全部
        int[] range = layerRange(sp, p);
        int next = p.layer() < 0 ? range[0] : p.layer() + 1;
        if (next > range[1]) next = -1;
        ACTIVE.put(sp.getUUID(), new Projection(p.dimension(), p.controller(), next));
        sp.displayClientMessage(next < 0 ? Component.translatable("mi.blueprint.all_layers")
                : Component.translatable("mi.blueprint.layer", next - range[0] + 1, range[1] - range[0] + 1), true);
        send(sp, false);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer sp) || level.getGameTime() % REFRESH != 0) return;
        if (!selected && sp.getOffhandItem() != stack) return;
        if (ACTIVE.containsKey(sp.getUUID())) send(sp, false);
    }

    private static int[] layerRange(ServerPlayer sp, Projection p) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (BlueprintPlan.Planned c : plan(sp, p)) {
            lo = Math.min(lo, c.layer());
            hi = Math.max(hi, c.layer());
        }
        return lo > hi ? new int[]{0, 0} : new int[]{lo, hi};
    }

    private static List<BlueprintPlan.Planned> plan(ServerPlayer sp, Projection p) {
        ServerLevel level = sp.serverLevel();
        if (!level.dimension().equals(p.dimension()) || !level.isLoaded(p.controller())
                || !(level.getBlockEntity(p.controller()) instanceof ControllerBlockEntity be)) return List.of();
        StructureDefinition def = BlueprintPlan.definitionFor(be).orElse(null);
        return def == null ? List.of() : BlueprintPlan.plan(level, be, def);
    }

    /** 把投影发给玩家；控制器没了就关闭投影。 */
    static void send(ServerPlayer sp, boolean announce) {
        Projection p = ACTIVE.get(sp.getUUID());
        if (p == null) return;
        List<BlueprintPlan.Planned> cells = plan(sp, p);
        if (cells.isEmpty()) {
            ACTIVE.remove(sp.getUUID());
            MiPlatform.get().sendToPlayer(sp, BlueprintPayload.clear());
            return;
        }
        int done = 0;
        List<BlueprintPayload.Ghost> ghosts = new ArrayList<>();
        for (BlueprintPlan.Planned c : cells) {
            if (c.ok()) {
                done++;
                continue;
            }
            if (p.layer() >= 0 && c.layer() != p.layer()) continue;
            boolean wrong = !sp.serverLevel().getBlockState(c.pos()).isAir();
            int id = c.suggestion() == null ? 0 : Block.getId(c.suggestion());
            if (ghosts.size() < 4096) ghosts.add(new BlueprintPayload.Ghost(c.pos(), id, wrong, c.matcher().describe()));
        }
        MiPlatform.get().sendToPlayer(sp, new BlueprintPayload(p.controller(), p.layer(), cells.size(), done, ghosts));
        if (announce) {
            sp.displayClientMessage(Component.translatable("mi.blueprint.projecting", done, cells.size())
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }
}
