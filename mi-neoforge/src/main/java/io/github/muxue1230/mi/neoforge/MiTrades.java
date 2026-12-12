package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.registry.MiDataComponents;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiItems;
import io.github.muxue1230.mi.material.MiMaterials;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import java.util.List;

/**
 * 村民交易（开发规格 v1 §4.7）：只新增，不改原版交易。
 * 工具匠（专家级）收钢锭、卖热处理过的碳素工具钢刀具；石匠（学徒级）收水泥、（老手级）卖耐火砖。
 */
public final class MiTrades {
    private MiTrades() {}

    public static void onTrades(VillagerTradesEvent e) {
        if (e.getType() == VillagerProfession.TOOLSMITH) {
            List<VillagerTrades.ItemListing> expert = e.getTrades().get(4);
            expert.add((trader, random) -> MiMaterials.item(MiConstants.id("steel"), MiConstants.id("ingot"))
                    .map(steel -> new MerchantOffer(new ItemCost(steel, 4), new ItemStack(Items.EMERALD), 12, 20, 0.05f))
                    .orElse(null));
            expert.add((trader, random) -> {
                ItemStack tool = new ItemStack(MiItems.CARBON_TOOL_STEEL_TOOL.get());
                tool.set(MiDataComponents.HEAT_TREATMENT.get(), 1);
                return new MerchantOffer(new ItemCost(Items.EMERALD, 12), tool, 3, 20, 0.2f);
            });
        } else if (e.getType() == VillagerProfession.MASON) {
            e.getTrades().get(2).add((trader, random) ->
                    new MerchantOffer(new ItemCost(MiItems.CEMENT.get(), 12), new ItemStack(Items.EMERALD), 16, 10, 0.05f));
            e.getTrades().get(3).add((trader, random) ->
                    new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(MiBlocks.REFRACTORY_BRICKS.get(), 4), 12, 10, 0.05f));
        }
    }
}
