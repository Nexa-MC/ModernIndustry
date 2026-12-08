package io.github.muxue1230.mi.logistics.fluid;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.core.MiCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.material.Fluid;

import java.util.HashMap;
import java.util.Map;

/**
 * 流体热物性：{@code data/<ns>/mi/fluid/<流体路径>.json}，文件 ID 即流体 ID。
 * 没有定义的流体使用 {@link FluidProperties#DEFAULT}（常温水，不冻结）。
 */
public final class FluidPropertiesManager extends SimpleJsonResourceReloadListener {
    public static final FluidPropertiesManager INSTANCE = new FluidPropertiesManager();
    private volatile Map<Fluid, FluidProperties> properties = Map.of();

    private FluidPropertiesManager() {
        super(new Gson(), "mi/fluid");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<Fluid, FluidProperties> map = new HashMap<>();
        files.forEach((id, json) -> {
            var fluid = BuiltInRegistries.FLUID.getOptional(id);
            if (fluid.isEmpty()) {
                MiCore.LOGGER.debug("流体热物性 {} 对应的流体不存在，跳过", id);
                return;
            }
            FluidProperties.CODEC.parse(JsonOps.INSTANCE, json)
                    .ifSuccess(p -> map.put(fluid.get(), p))
                    .ifError(e -> MiCore.LOGGER.error("流体热物性 {} 解析失败：{}", id, e.message()));
        });
        properties = Map.copyOf(map);
    }

    public FluidProperties get(Fluid fluid) {
        return properties.getOrDefault(fluid, FluidProperties.DEFAULT);
    }
}
