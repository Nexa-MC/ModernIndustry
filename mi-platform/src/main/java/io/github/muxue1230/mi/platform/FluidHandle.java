package io.github.muxue1230.mi.platform;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** 平台注册好的一种流体。气体没有方块和桶。 */
public interface FluidHandle extends Supplier<Fluid> {
    FluidSpec spec();

    ResourceLocation id();

    /** 源流体。 */
    @Override
    Fluid get();

    Fluid flowing();

    @Nullable
    Block block();

    @Nullable
    Item bucket();
}
