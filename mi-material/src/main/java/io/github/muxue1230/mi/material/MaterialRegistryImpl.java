package io.github.muxue1230.mi.material;

import io.github.muxue1230.mi.api.material.Material;
import io.github.muxue1230.mi.api.material.MaterialForm;
import io.github.muxue1230.mi.api.material.MaterialRegistry;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** 启动时由 {@link MaterialLoader} 填充，之后只读。 */
public final class MaterialRegistryImpl implements MaterialRegistry {
    private final Map<ResourceLocation, MaterialDefinition> materials;

    MaterialRegistryImpl(Map<ResourceLocation, MaterialDefinition> materials) {
        this.materials = Collections.unmodifiableMap(new LinkedHashMap<>(materials));
    }

    @Override
    public Optional<Material> material(ResourceLocation id) {
        return Optional.ofNullable(materials.get(id));
    }

    @Override
    public Collection<MaterialDefinition> materials() {
        return materials.values();
    }

    @Override
    public Optional<MaterialForm> form(ResourceLocation id) {
        return MaterialForms.get(id);
    }

    @Override
    public Collection<MaterialForm> forms() {
        return MaterialForms.all();
    }
}
