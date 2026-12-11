package io.github.muxue1230.mi.machines.gui;

import io.github.muxue1230.mi.api.MiConstants;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 客户端 → 服务端：设备界面里文本框的内容（控制程序、标签）。 */
public record DeviceTextPayload(int containerId, int id, String text) implements CustomPacketPayload {
    public static final int MAX = 8192;
    public static final Type<DeviceTextPayload> TYPE = new Type<>(MiConstants.id("device_text"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeviceTextPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeviceTextPayload::containerId,
            ByteBufCodecs.VAR_INT, DeviceTextPayload::id,
            ByteBufCodecs.stringUtf8(MAX), DeviceTextPayload::text,
            DeviceTextPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
