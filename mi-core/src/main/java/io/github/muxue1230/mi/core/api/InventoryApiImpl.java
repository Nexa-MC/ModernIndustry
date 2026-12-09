package io.github.muxue1230.mi.core.api;

import io.github.muxue1230.mi.api.inventory.InventoryApi;
import io.github.muxue1230.mi.api.inventory.InventoryProvider;
import io.github.muxue1230.mi.api.inventory.InventoryView;
import io.github.muxue1230.mi.api.inventory.Reservation;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * {@link InventoryApi} 的 Core 实现：来源按优先级询问，内置来源是平台物品能力（原版容器、其他模组、MI 端口）。
 * 预留只记账、不落盘（重启即释放，最长也只是 TTL），到期在下一次访问时清理。
 */
public final class InventoryApiImpl implements InventoryApi {
    public static final InventoryApiImpl INSTANCE = new InventoryApiImpl();

    private record Entry(int priority, InventoryProvider provider) {}

    private final List<Entry> providers = new CopyOnWriteArrayList<>();
    private final Map<UUID, Reservation> reservations = new LinkedHashMap<>();

    private InventoryApiImpl() {
        registerProvider(0, (level, pos, side) -> {
            List<ItemStack> items = MiPlatform.get().transfer().snapshotItems(level, pos, side);
            return items == null ? null : new ListView(items);
        });
    }

    /** 不可变列表快照。 */
    record ListView(List<ItemStack> items) implements InventoryView {
        @Override
        public int slots() {
            return items.size();
        }

        @Override
        public ItemStack get(int slot) {
            return items.get(slot).copy();
        }
    }

    @Override
    public synchronized void registerProvider(int priority, InventoryProvider provider) {
        List<Entry> list = new ArrayList<>(providers);
        list.add(new Entry(priority, provider));
        list.sort(Comparator.comparingInt(Entry::priority).reversed());
        providers.clear();
        providers.addAll(list);
    }

    @Override
    public InventoryView view(ServerLevel level, BlockPos pos, @Nullable Direction side) {
        for (Entry e : providers) {
            InventoryView v = e.provider.view(level, pos, side);
            if (v != null) return v;
        }
        return InventoryView.EMPTY;
    }

    @Override
    public synchronized Optional<Reservation> reserve(ServerLevel level, BlockPos pos, ItemStack template, int count, int ttlTicks) {
        if (count <= 0 || ttlTicks <= 0 || template.isEmpty()) return Optional.empty();
        if (available(level, pos, template) < count) return Optional.empty();
        Reservation r = new Reservation(UUID.randomUUID(), level.dimension(), pos.immutable(), template.copyWithCount(1),
                count, level.getGameTime() + ttlTicks);
        reservations.put(r.id(), r);
        return Optional.of(r);
    }

    @Override
    public synchronized boolean release(ServerLevel level, UUID reservation) {
        expire(level);
        return reservations.remove(reservation) != null;
    }

    @Override
    public synchronized List<Reservation> reservations(ServerLevel level, BlockPos pos) {
        expire(level);
        List<Reservation> out = new ArrayList<>();
        ResourceKey<Level> dim = level.dimension();
        for (Reservation r : reservations.values()) if (r.dimension().equals(dim) && r.pos().equals(pos)) out.add(r);
        return out;
    }

    @Override
    public synchronized long available(ServerLevel level, BlockPos pos, ItemStack template) {
        long have = view(level, pos, null).count(s -> ItemStack.isSameItemSameComponents(s, template));
        long held = 0;
        for (Reservation r : reservations(level, pos)) {
            if (ItemStack.isSameItemSameComponents(r.template(), template)) held += r.count();
        }
        return Math.max(0, have - held);
    }

    private void expire(ServerLevel level) {
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        reservations.values().removeIf(r -> r.dimension().equals(dim) && r.expiresAt() <= now);
    }

    /** 测试用：清空所有预留。 */
    public synchronized void clearReservations() {
        reservations.clear();
    }

    static Map<UUID, Reservation> snapshot() {
        synchronized (INSTANCE) {
            return new HashMap<>(INSTANCE.reservations);
        }
    }
}
