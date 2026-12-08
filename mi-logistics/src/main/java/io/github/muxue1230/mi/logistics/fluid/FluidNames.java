package io.github.muxue1230.mi.logistics.fluid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;

/** 流体显示名：按 {@code fluid_type.<ns>.<path>} 翻译（NeoForge 的流体类型键，原版流体也有）。 */
public final class FluidNames {
    private FluidNames() {}

    public static Component name(Fluid fluid) {
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        return Component.translatable("fluid_type." + id.getNamespace() + "." + id.getPath());
    }
}
