package io.github.muxue1230.mi.neoforge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.muxue1230.mi.core.MiCore;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 删除内容的重映射（主规格：遗留占位方块）：读 jar 里的 {@code mi_remap.json}，
 * 在注册阶段给方块、物品、方块实体类型加别名，旧存档里的旧 ID 就指到新 ID（一般是遗留占位方块）。
 */
final class MiRemap {
    private static JsonObject table;

    private MiRemap() {}

    static JsonObject table() {
        if (table == null) {
            table = new JsonObject();
            try (InputStream in = MiRemap.class.getResourceAsStream("/mi_remap.json")) {
                if (in != null) table = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                MiCore.LOGGER.error("读取 mi_remap.json 失败，跳过重映射", e);
            }
        }
        return table;
    }

    static void onRegister(RegisterEvent event) {
        apply(event, Registries.BLOCK, "blocks");
        apply(event, Registries.ITEM, "items");
        apply(event, Registries.BLOCK_ENTITY_TYPE, "block_entity_types");
    }

    private static <T> void apply(RegisterEvent event, ResourceKey<? extends Registry<T>> key, String section) {
        if (!event.getRegistryKey().equals(key)) return;
        JsonObject s = table().has(section) ? table().getAsJsonObject(section) : new JsonObject();
        Registry<T> registry = event.getRegistry(key);
        if (registry == null) return;
        for (Map.Entry<String, com.google.gson.JsonElement> e : s.entrySet()) {
            ResourceLocation from = ResourceLocation.tryParse(e.getKey());
            ResourceLocation to = ResourceLocation.tryParse(e.getValue().getAsString());
            if (from == null || to == null) continue;
            registry.addAlias(from, to);
            MiCore.LOGGER.info("重映射 {} {} → {}", section, from, to);
        }
    }
}
