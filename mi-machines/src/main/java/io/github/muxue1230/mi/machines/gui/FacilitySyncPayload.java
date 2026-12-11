package io.github.muxue1230.mi.machines.gui;

import io.github.muxue1230.mi.api.MiConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 服务端每半秒把打开的设施界面的状态（数据点、流体、能量、进度）发给客户端。 */
public record FacilitySyncPayload(int containerId, CompoundTag data) implements CustomPacketPayload {
    public static final Type<FacilitySyncPayload> TYPE = new Type<>(MiConstants.id("facility_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FacilitySyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FacilitySyncPayload::containerId,
            ByteBufCodecs.COMPOUND_TAG, FacilitySyncPayload::data,
            FacilitySyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
