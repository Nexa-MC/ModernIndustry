package io.github.muxue1230.mi.machines.gui;

import net.minecraft.nbt.CompoundTag;

/** 接收 {@link FacilitySyncPayload} 的菜单。 */
public interface SyncedMenu {
    void receive(CompoundTag data);

    CompoundTag data();
}
