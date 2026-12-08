package io.github.muxue1230.mi.material;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.muxue1230.mi.core.MiCore;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 材料在启动阶段加载：材料决定要自动生成哪些物品，而物品必须在注册表冻结前注册，
 * 所以材料定义不能走世界数据包重载。来源（后者覆盖前者）：
 * <ol>
 *   <li>所有模组 jar 中的 {@code data/<ns>/mi/material/*.json}（MI Core 与衍生模组）</li>
 *   <li>{@code config/mi/material/<ns>/*.json}（整合包作者新增或覆盖材料，无需写代码）</li>
 * </ol>
 * 材料的平衡数值（产能、能耗）仍放在世界数据包里，可随时重载。
 */
public final class MaterialLoader {
    public static final String DIRECTORY = "mi/material";

    private MaterialLoader() {}

    public static MaterialRegistryImpl load() {
        Map<ResourceLocation, MaterialDefinition> result = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        MiPlatform.get().scanModData(DIRECTORY, (modId, id, stream) -> {
            try (Reader reader = new InputStreamReader(stream.open(), StandardCharsets.UTF_8)) {
                decode(id, JsonParser.parseReader(reader), "模组 " + modId, result, errors);
            }
        });
        Path configRoot = MiPlatform.get().configDir().resolve("mi").resolve("material");
        if (Files.isDirectory(configRoot)) {
            try (Stream<Path> files = Files.walk(configRoot)) {
                for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                    Path rel = configRoot.relativize(file);
                    if (rel.getNameCount() < 2) {
                        errors.add("配置材料必须放在命名空间子目录中：" + file);
                        continue;
                    }
                    String ns = rel.getName(0).toString();
                    String path = rel.subpath(1, rel.getNameCount()).toString().replace('\\', '/');
                    path = path.substring(0, path.length() - ".json".length());
                    ResourceLocation id = ResourceLocation.tryBuild(ns, path);
                    if (id == null) {
                        errors.add("非法的材料 ID：" + file);
                        continue;
                    }
                    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        decode(id, JsonParser.parseReader(reader), "配置 " + file, result, errors);
                    }
                }
            } catch (IOException e) {
                errors.add("读取配置材料目录失败：" + e);
            }
        }
        MaterialForms.freeze();
        errors.forEach(MiCore.LOGGER::error);
        MiCore.LOGGER.info("已加载 {} 种材料", result.size());
        return new MaterialRegistryImpl(result);
    }

    static void decode(ResourceLocation id, JsonElement json, String source,
                       Map<ResourceLocation, MaterialDefinition> out, List<String> errors) {
        MaterialDefinition.codec(id).parse(JsonOps.INSTANCE, json)
                .ifSuccess(def -> {
                    for (ResourceLocation form : def.forms()) {
                        if (MaterialForms.get(form).isEmpty()) {
                            errors.add("材料 " + id + "（" + source + "）引用了未知形态 " + form);
                            return;
                        }
                    }
                    out.put(id, def);
                })
                .ifError(err -> errors.add("材料 " + id + "（" + source + "）解析失败：" + err.message()));
    }
}
