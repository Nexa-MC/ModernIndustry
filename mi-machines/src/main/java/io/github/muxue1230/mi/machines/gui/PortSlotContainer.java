package io.github.muxue1230.mi.machines.gui;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** 9 格代理容器：指向当前选中的物品端口；切换端口时槽位内容跟着变，由原版的槽位同步发给客户端。 */
final class PortSlotContainer implements Container {
    private final Supplier<@Nullable Container> delegate;

    PortSlotContainer(Supplier<@Nullable Container> delegate) {
        this.delegate = delegate;
    }

    @Nullable Container target() {
        return delegate.get();
    }

    @Override public int getContainerSize() { return 9; }

    @Override
    public boolean isEmpty() {
        Container c = target();
        return c == null || c.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        Container c = target();
        return c == null || slot >= c.getContainerSize() ? ItemStack.EMPTY : c.getItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        Container c = target();
        return c == null || slot >= c.getContainerSize() ? ItemStack.EMPTY : c.removeItem(slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        Container c = target();
        return c == null || slot >= c.getContainerSize() ? ItemStack.EMPTY : c.removeItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        Container c = target();
        if (c != null && slot < c.getContainerSize()) c.setItem(slot, stack);
    }

    @Override
    public void setChanged() {
        Container c = target();
        if (c != null) c.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {}
}
