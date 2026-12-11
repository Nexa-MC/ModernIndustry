package io.github.muxue1230.mi.multiblock.definition;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** 模块槽：允许的模块类型，以及成型时是否必须装模块。 */
public record SlotDefinition(String name, Set<ResourceLocation> modules, boolean required) {
    public SlotDefinition {
        modules = Set.copyOf(modules);
    }

}
