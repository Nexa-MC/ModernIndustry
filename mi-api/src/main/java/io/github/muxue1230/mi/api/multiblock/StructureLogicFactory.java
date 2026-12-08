package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.nbt.CompoundTag;

/** 根据结构定义的 parameters 创建业务逻辑实例。 */
@FunctionalInterface
public interface StructureLogicFactory {
    StructureLogic create(CompoundTag parameters);
}
