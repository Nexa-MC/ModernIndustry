package io.github.muxue1230.mi.platform;

import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;

/** {@link MiPlatform#scanModData} 的回调。id 为去掉目录前缀和 .json 后缀的资源 ID。 */
@FunctionalInterface
public interface ModResourceVisitor {
    void visit(String sourceModId, ResourceLocation id, InputStreamSupplier stream) throws IOException;

    @FunctionalInterface
    interface InputStreamSupplier {
        InputStream open() throws IOException;
    }
}
