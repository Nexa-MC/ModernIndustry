package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** 与加载器无关的结构事件（StructureFormed / StructureInvalidated / 拆除）。 */
public interface StructureListener {
    default void onFormed(ServerLevel level, BlockPos controller, ResourceLocation structureId) {}

    default void onInvalidated(ServerLevel level, BlockPos controller, ResourceLocation structureId) {}

    default void onDismantled(ServerLevel level, BlockPos controller, ResourceLocation structureId) {}
}
