package io.github.muxue1230.mi.neoforge.compat.create;

import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** 客户端：耦合器里转动的轴用 Create 的轴渲染。 */
final class CreateClient {
    private CreateClient() {}

    static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
                e -> e.registerBlockEntityRenderer(CreateCompat.POWER_COUPLER_BLOCK_ENTITY.get(), ShaftRenderer::new));
    }
}
