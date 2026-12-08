package io.github.muxue1230.mi.api;

import io.github.muxue1230.mi.api.material.MaterialRegistry;
import io.github.muxue1230.mi.api.multiblock.StructureApi;

import java.util.Objects;

/**
 * MI 对外 API 的静态入口。衍生模组只依赖 mi-api，不直接引用 Core 的实现类（主规格 0.2）。
 * 实现由 MI Core 在模组构造阶段安装。
 */
public final class MiApi {
    private static volatile StructureApi structures;
    private static volatile MaterialRegistry materials;

    private MiApi() {}

    public static StructureApi structures() {
        return Objects.requireNonNull(structures, "MI Core 尚未初始化多方块框架");
    }

    public static MaterialRegistry materials() {
        return Objects.requireNonNull(materials, "MI Core 尚未加载材料");
    }

    /** 仅供 MI Core 内部调用。 */
    public static final class Internal {
        private Internal() {}

        public static void install(StructureApi structureApi) {
            structures = structureApi;
        }

        public static void install(MaterialRegistry materialRegistry) {
            materials = materialRegistry;
        }
    }
}
