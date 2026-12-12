package io.github.muxue1230.mi.machines.env;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.muxue1230.mi.api.fluid.FluidProperties;
import io.github.muxue1230.mi.core.MiCore;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.HashMap;
import java.util.Map;

/**
 * 污染物表：{@code data/<ns>/mi/pollutant/*.json}，所有文件合并，后加载的覆盖先加载的。
 * <pre>{"fluids": {"mi:flue_gas": {"air": 100}}, "items": {"mi:tailings": {"soil": 3}}}</pre>
 * 流体按每 1000 mB、物品按每个计污染点。表里没有的流体按热物性兜底：有害气体每 1000 mB 大气 50，
 * 有害或腐蚀性液体水体 10，其余不计。
 */
public final class Pollutants extends SimpleJsonResourceReloadListener {
    public static final Pollutants INSTANCE = new Pollutants();
    private static final int[] NONE = new int[PollutionMath.MEDIA];

    private volatile Map<Fluid, int[]> fluids = Map.of();
    private volatile Map<Item, int[]> items = Map.of();

    private Pollutants() {
        super(new Gson(), "mi/pollutant");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<Fluid, int[]> f = new HashMap<>();
        Map<Item, int[]> it = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("fluids")) o.getAsJsonObject("fluids").entrySet().forEach(e ->
                        BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(e.getKey()))
                                .ifPresent(fl -> f.put(fl, parse(e.getValue().getAsJsonObject()))));
                if (o.has("items")) o.getAsJsonObject("items").entrySet().forEach(e ->
                        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(e.getKey()))
                                .ifPresent(i -> it.put(i, parse(e.getValue().getAsJsonObject()))));
            } catch (RuntimeException e) {
                MiCore.LOGGER.error("污染物表 {} 解析失败：{}", file, e.getMessage());
            }
        });
        fluids = Map.copyOf(f);
        items = Map.copyOf(it);
    }

    private static int[] parse(JsonObject o) {
        int[] v = new int[PollutionMath.MEDIA];
        if (o.has("air")) v[PollutionMath.AIR] = Math.max(0, o.get("air").getAsInt());
        if (o.has("water")) v[PollutionMath.WATER] = Math.max(0, o.get("water").getAsInt());
        if (o.has("soil")) v[PollutionMath.SOIL] = Math.max(0, o.get("soil").getAsInt());
        return v;
    }

    /** 每 1000 mB 的污染点（大气、水体、土壤）。 */
    public int[] fluid(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return NONE;
        int[] v = fluids.get(fluid);
        if (v != null) return v;
        FluidProperties p = FluidPropertiesManager.INSTANCE.get(fluid);
        if (p.gaseous() && p.hazardous()) return new int[] {50, 0, 0};
        if (!p.gaseous() && (p.hazardous() || p.corrosive())) return new int[] {0, 10, 0};
        return NONE;
    }

    /** 每个物品的污染点。 */
    public int[] item(Item item) {
        return items.getOrDefault(item, NONE);
    }

    public boolean isWaste(Item item) {
        int[] v = items.get(item);
        return v != null && (v[0] | v[1] | v[2]) != 0;
    }
}
