package io.github.muxue1230.mi.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** MI 的数据包：通用代码在构造阶段登记，NeoForge 的注册事件里统一注册。 */
final class NeoForgeNetwork {
    private record Entry(CustomPacketPayload.Type<?> type, StreamCodec<? super RegistryFriendlyByteBuf, ?> codec,
                         BiConsumer<Object, ServerPlayer> server) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static final Map<CustomPacketPayload.Type<?>, Consumer<Object>> CLIENT = new ConcurrentHashMap<>();

    private NeoForgeNetwork() {}

    static void bind(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, NeoForgeNetwork::register);
    }

    static <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        ENTRIES.add(new Entry(type, codec, null));
    }

    @SuppressWarnings("unchecked")
    static <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                                                            BiConsumer<T, ServerPlayer> handler) {
        ENTRIES.add(new Entry(type, codec, (BiConsumer<Object, ServerPlayer>) (BiConsumer<?, ServerPlayer>) handler));
    }

    @SuppressWarnings("unchecked")
    static <T extends CustomPacketPayload> void clientHandler(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        CLIENT.put(type, (Consumer<Object>) (Consumer<?>) handler);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        for (Entry e : ENTRIES) {
            CustomPacketPayload.Type type = e.type();
            StreamCodec codec = e.codec();
            if (e.server() == null) {
                r.playToClient(type, codec, (payload, ctx) -> {
                    Consumer<Object> h = CLIENT.get(type);
                    if (h != null) ctx.enqueueWork(() -> h.accept(payload));
                });
            } else {
                BiConsumer<Object, ServerPlayer> h = e.server();
                r.playToServer(type, codec, (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) h.accept(payload, sp);
                }));
            }
        }
    }
}
