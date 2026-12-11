package io.github.muxue1230.mi.machines.gui;

import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.multiblock.PortInfo;
import io.github.muxue1230.mi.api.multiblock.StructureState;
import io.github.muxue1230.mi.logistics.port.FluidPortBlockEntity;
import io.github.muxue1230.mi.machines.power.EnergyPortBlockEntity;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.match.MatchError;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Locale;

/** 汇总设施界面要显示的状态，打成 NBT 发给客户端。 */
public final class FacilitySync {
    private FacilitySync() {}

    public static CompoundTag build(ControllerBlockEntity be) {
        CompoundTag tag = new CompoundTag();
        tag.putString("state", be.state().getSerializedName());
        tag.putString("status", be.machine().status().getSerializedName());
        tag.putString("reason", be.machine().reason().translationKey());
        var registries = be.getLevel().registryAccess();
        if (be.state() != StructureState.FORMED) {
            ListTag errors = new ListTag();
            int n = 0;
            for (MatchError e : be.lastErrors()) {
                if (n++ >= 6) break;
                errors.add(StringTag.valueOf(Component.Serializer.toJson(e.describe(), registries)));
            }
            tag.put("errors", errors);
            return tag;
        }
        ListTag dp = new ListTag();
        if (be.logic() != null) {
            be.logic().writeDataPoints(new DataPointSink() {
                private void add(String name, String text, double value) {
                    CompoundTag t = new CompoundTag();
                    t.putString("k", name);
                    t.putString("v", text);
                    t.putDouble("n", value);
                    dp.add(t);
                }

                @Override public void put(String name, long value) { add(name, Long.toString(value), value); }
                @Override public void put(String name, double value) { add(name, String.format(Locale.ROOT, "%.2f", value), value); }
                @Override public void put(String name, boolean value) { add(name, value ? "✔" : "✘", value ? 1 : 0); }
                @Override public void put(String name, String value) { if (!value.isEmpty()) add(name, value, Double.NaN); }
            });
            if (be.logic() instanceof GuiProgress gp) tag.putDouble("progress", gp.guiProgress());
        }
        tag.put("dp", dp);
        ListTag fluids = new ListTag();
        ListTag energy = new ListTag();
        for (PortInfo p : be.context().ports()) {
            BlockEntity pbe = be.getLevel().getBlockEntity(p.pos());
            if (pbe instanceof FluidPortBlockEntity fp) {
                CompoundTag t = new CompoundTag();
                t.putString("role", p.role().getSerializedName());
                t.putString("block", pbe.getBlockState().getBlock().getDescriptionId());
                if (!fp.tank().isEmpty()) {
                    t.putString("fluid", BuiltInRegistries.FLUID.getKey(fp.tank().fluid()).toString());
                    t.putLong("amount", fp.tank().amount());
                    t.putInt("temp", fp.tank().temperature());
                    t.putLong("pressure", fp.tank().content().pressure());
                }
                t.putLong("cap", fp.tank().capacity());
                fluids.add(t);
            } else if (pbe instanceof EnergyPortBlockEntity ep) {
                CompoundTag t = new CompoundTag();
                t.putString("role", p.role().getSerializedName());
                t.putString("block", pbe.getBlockState().getBlock().getDescriptionId());
                t.putString("medium", ep.medium().id().toString());
                t.putLong("stored", ep.buffer().stored());
                t.putLong("cap", ep.buffer().capacity());
                t.putDouble("rpm", ep.rpm());
                energy.add(t);
            }
        }
        tag.put("fluids", fluids);
        tag.put("energy", energy);
        return tag;
    }
}
