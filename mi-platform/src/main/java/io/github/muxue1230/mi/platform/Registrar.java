package io.github.muxue1230.mi.platform;

import java.util.Collection;
import java.util.function.Supplier;

/** 延迟注册器：注册条目在加载器的注册阶段才真正创建。 */
public interface Registrar<T> {
    String namespace();

    <R extends T> RegistryRef<R> register(String path, Supplier<R> factory);

    Collection<? extends RegistryRef<? extends T>> entries();
}
