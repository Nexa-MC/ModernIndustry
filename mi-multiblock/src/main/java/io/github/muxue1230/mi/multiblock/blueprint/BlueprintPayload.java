package io.github.muxue1230.mi.multiblock.blueprint;

import io.github.muxue1230.mi.api.MiConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * 服务端 → 客户端：建造投影的内容。{@code total < 0} 表示关闭投影。
 * {@code layer < 0} 表示显示全部层，否则只含这一层（相对控制器的 y）。
 */
public record BlueprintPayload(BlockPos controller, int layer, int total, int done, List<Ghost> ghosts) implements CustomPacketPayload {
    public static final Type<BlueprintPayload> TYPE = new Type<>(MiConstants.id("blueprint"));

    /** 一格：{@code stateId} 是该放的方块状态（{@code Block.getId}），{@code wrong} 表示这里放了别的东西。 */
    public record Ghost(BlockPos pos, int stateId, boolean wrong, String expected) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ghost> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Ghost::pos, ByteBufCodecs.VAR_INT, Ghost::stateId,
                ByteBufCodecs.BOOL, Ghost::wrong, ByteBufCodecs.STRING_UTF8, Ghost::expected, Ghost::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BlueprintPayload::controller, ByteBufCodecs.VAR_INT, BlueprintPayload::layer,
            ByteBufCodecs.VAR_INT, BlueprintPayload::total, ByteBufCodecs.VAR_INT, BlueprintPayload::done,
            Ghost.CODEC.apply(ByteBufCodecs.list(4096)), BlueprintPayload::ghosts, BlueprintPayload::new);

    public static BlueprintPayload clear() {
        return new BlueprintPayload(BlockPos.ZERO, -1, -1, 0, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
