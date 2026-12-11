package io.github.muxue1230.mi.neoforge.compat.ae2;

import appeng.api.AECapabilities;
import appeng.api.networking.IGridNode;
import appeng.api.stacks.AEItemKey;
import io.github.muxue1230.mi.api.MiApi;
import io.github.muxue1230.mi.api.inventory.InventoryProvider;
import io.github.muxue1230.mi.api.inventory.InventoryView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用能源 2 兼容（C1，主规格 7.7）：只读。库存传感器 / 物流漏斗贴着任何连在 ME 网络上的方块
 * （线缆、接口、驱动器……）时，现代工业的库存接口看到的是整个 ME 网络的物品，PLC 的 inventory_count 和库存传感器都能读。
 * 不提供取货句柄：现代工业不从 ME 网络里拿东西，只读数（C1 的边界）。
 */
public final class Ae2Compat {
    /** 高于 Core 内置的平台物品能力（0），这样 ME 接口读到的是整个网络而不是接口自己的几格。 */
    public static final int PRIORITY = 50;

    private Ae2Compat() {}

    public static void init() {
        MiApi.inventory().registerProvider(PRIORITY, new InventoryProvider() {
            @Override
            public @Nullable InventoryView view(ServerLevel level, BlockPos pos, @Nullable Direction side) {
                return networkView(level, pos, side);
            }
        });
    }

    static @Nullable InventoryView networkView(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        var host = level.getCapability(AECapabilities.IN_WORLD_GRID_NODE_HOST, pos, null);
        if (host == null) return null;
        IGridNode node = side == null ? null : host.getGridNode(side);
        if (node == null) node = host.getGridNode(null);
        if (node == null) {
            for (Direction d : Direction.values()) {
                node = host.getGridNode(d);
                if (node != null) break;
            }
        }
        if (node == null || !node.isActive()) return null;  // 没电或没频道：当作读不到，交给下一个来源
        List<ItemStack> stacks = new ArrayList<>();
        for (var e : node.getGrid().getStorageService().getCachedInventory()) {
            if (e.getKey() instanceof AEItemKey key && e.getLongValue() > 0) {
                stacks.add(key.toStack((int) Math.min(Integer.MAX_VALUE, e.getLongValue())));
            }
        }
        return new InventoryView() {
            @Override public int slots() { return stacks.size(); }
            @Override public ItemStack get(int slot) { return stacks.get(slot).copy(); }
        };
    }
}
