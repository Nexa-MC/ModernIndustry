package io.github.muxue1230.mi.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Path;
import java.util.function.BiFunction;
import java.util.ServiceLoader;

/**
 * 加载器抽象（主规格 7.1 mi-platform）。通用模块只通过它接触加载器：注册、事件、资源扫描、配置目录。
 * 首发只有 NeoForge 实现（mi-neoforge），二期加 Fabric 实现。实现通过 {@link ServiceLoader} 发现。
 */
public interface MiPlatform {
    static MiPlatform get() {
        return Holder.INSTANCE;
    }

    /** 例如 "neoforge"。 */
    String loaderName();

    boolean isPhysicalClient();

    boolean isDevelopmentEnvironment();

    boolean isModLoaded(String modId);

    Path configDir();

    /** 为指定命名空间创建一个延迟注册器。注册在加载器的注册阶段统一完成。 */
    <T> Registrar<T> registrar(ResourceKey<? extends Registry<T>> registry, String namespace);

    /**
     * 启动阶段（注册表冻结前）扫描所有已加载模组的资源：{@code data/<ns>/<directory>/**.json}。
     * 用于必须在注册前确定的数据，例如决定自动生成哪些物品的材料定义。
     */
    void scanModData(String directory, ModResourceVisitor visitor);

    /** 创建方块实体类型（原版的工厂接口不公开，由平台实现代为构造）。 */
    <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block... validBlocks);

    /**
     * 注册一种流体（源、流动、流体类型；液体另有方块与桶）。必须在模组构造阶段调用。
     * 方块与桶的模型、贴图由平台的客户端部分处理。
     */
    FluidHandle registerFluid(String namespace, FluidSpec spec);

    /** 与相邻方块交换物品和流体。 */
    Transfer transfer();

    /** 平台无关的事件总线；平台实现负责在合适的时机触发。 */
    PlatformEvents events();

    final class Holder {
        private static final MiPlatform INSTANCE = ServiceLoader.load(MiPlatform.class, MiPlatform.class.getClassLoader())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("找不到 MiPlatform 实现：请确认安装的是对应加载器的 MI 版本"));

        private Holder() {}
    }
}
