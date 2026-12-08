package io.github.muxue1230.mi.material.alloy;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.muxue1230.mi.core.MiCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 世界数据包中的合金定义：{@code data/<ns>/mi/alloy/*.json}，可随 /reload 重载。 */
public final class AlloyManager extends SimpleJsonResourceReloadListener {
    public static final AlloyManager INSTANCE = new AlloyManager();
    private volatile Map<ResourceLocation, AlloyDefinition> alloys = Map.of();

    private AlloyManager() {
        super(new Gson(), "mi/alloy");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, AlloyDefinition> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> AlloyDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .ifSuccess(def -> loaded.put(id, def))
                .ifError(err -> MiCore.LOGGER.error("合金 {} 解析失败：{}", id, err.message())));
        alloys = Collections.unmodifiableMap(loaded);
        MiCore.LOGGER.info("已加载 {} 种合金", loaded.size());
    }

    public Collection<AlloyDefinition> alloys() {
        return alloys.values();
    }
}
