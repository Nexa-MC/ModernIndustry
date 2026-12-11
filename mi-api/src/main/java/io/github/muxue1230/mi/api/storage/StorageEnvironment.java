package io.github.muxue1230.mi.api.storage;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

import java.util.Set;

/**
 * 库房环境（仓储设计稿）：冷库、危险品库等由 MI: Storage 计算后提供给存储条件判断。
 *
 * @param temperature 0.1 K
 * @param humidity    相对湿度 0–1
 * @param traits      库房特征，如 {@code mi_storage:sealed}、{@code mi_storage:hazmat_rated}
 */
@ApiStatus.Experimental
public record StorageEnvironment(int temperature, double humidity, Set<ResourceLocation> traits) {
    public StorageEnvironment {
        traits = Set.copyOf(traits);
    }

    public boolean has(ResourceLocation trait) {
        return traits.contains(trait);
    }
}
