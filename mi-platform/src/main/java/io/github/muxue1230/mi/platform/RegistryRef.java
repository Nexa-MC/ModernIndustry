package io.github.muxue1230.mi.platform;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

/** 对已注册（或即将注册）条目的引用。注册完成前调用 {@link #get()} 会抛出异常。 */
public interface RegistryRef<T> extends Supplier<T> {
    ResourceLocation id();

    Holder<? super T> holder();

    boolean isBound();
}
