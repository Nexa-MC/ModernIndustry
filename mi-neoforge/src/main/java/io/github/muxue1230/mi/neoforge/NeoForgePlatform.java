package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.platform.FluidHandle;
import io.github.muxue1230.mi.platform.FluidSpec;
import io.github.muxue1230.mi.platform.MiPlatform;
import io.github.muxue1230.mi.platform.Transfer;
import io.github.muxue1230.mi.platform.ModResourceVisitor;
import io.github.muxue1230.mi.platform.PlatformEvents;
import io.github.muxue1230.mi.platform.Registrar;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** {@link MiPlatform} 的 NeoForge 实现。通过 META-INF/services 被发现。 */
public final class NeoForgePlatform implements MiPlatform {
    private static IEventBus modBus;
    private final PlatformEvents events = new PlatformEvents();
    private final Transfer transfer = new NeoForgeTransfer();

    /** 必须在 MI 通用代码初始化前调用。 */
    static void bindModBus(IEventBus bus) {
        modBus = bus;
    }

    @Override
    public String loaderName() {
        return "neoforge";
    }

    @Override
    public boolean isPhysicalClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return !FMLEnvironment.production;
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public <T> Registrar<T> registrar(ResourceKey<? extends Registry<T>> registry, String namespace) {
        DeferredRegister<T> dr = DeferredRegister.create(registry, namespace);
        dr.register(Objects.requireNonNull(modBus, "MI 的 NeoForge 模组总线尚未绑定"));
        return new NeoRegistrar<>(dr);
    }

    @Override
    public void scanModData(String directory, ModResourceVisitor visitor) {
        for (IModFileInfo info : ModList.get().getModFiles()) {
            String modId = info.getMods().isEmpty() ? info.getFile().getFileName() : info.getMods().getFirst().getModId();
            Path dataRoot = info.getFile().findResource("data");
            if (!Files.isDirectory(dataRoot)) continue;
            try (Stream<Path> namespaces = Files.list(dataRoot)) {
                for (Path nsDir : (Iterable<Path>) namespaces::iterator) {
                    Path dir = nsDir.resolve(directory);
                    if (!Files.isDirectory(dir)) continue;
                    String ns = nsDir.getFileName().toString().replace("/", "");
                    try (Stream<Path> files = Files.walk(dir)) {
                        for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".json"))::iterator) {
                            String rel = dir.relativize(file).toString().replace('\\', '/');
                            ResourceLocation id = ResourceLocation.tryBuild(ns, rel.substring(0, rel.length() - ".json".length()));
                            if (id != null) visitor.visit(modId, id, () -> Files.newInputStream(file));
                        }
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("扫描模组 " + modId + " 的 data/*/" + directory + " 失败", e);
            }
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(BiFunction<BlockPos, BlockState, T> factory, Block... validBlocks) {
        //noinspection DataFlowIssue
        return BlockEntityType.Builder.<T>of(factory::apply, validBlocks).build(null);
    }

    @Override
    public FluidHandle registerFluid(String namespace, FluidSpec spec) {
        return NeoForgeFluids.register(namespace, spec, Objects.requireNonNull(modBus, "MI 的 NeoForge 模组总线尚未绑定"));
    }

    @Override
    public Transfer transfer() {
        return transfer;
    }

    @Override
    public PlatformEvents events() {
        return events;
    }

    private static final class NeoRegistrar<T> implements Registrar<T> {
        private final DeferredRegister<T> register;
        private final List<Ref<T, ? extends T>> entries = new ArrayList<>();

        NeoRegistrar(DeferredRegister<T> register) {
            this.register = register;
        }

        @Override
        public String namespace() {
            return register.getNamespace();
        }

        @Override
        public <R extends T> RegistryRef<R> register(String path, Supplier<R> factory) {
            Ref<T, R> ref = new Ref<>(register.register(path, factory));
            entries.add(ref);
            return ref;
        }

        @Override
        public Collection<? extends RegistryRef<? extends T>> entries() {
            return Collections.unmodifiableList(entries);
        }
    }

    private record Ref<T, R extends T>(DeferredHolder<T, R> deferred) implements RegistryRef<R> {
        @Override public R get() { return deferred.get(); }
        @Override public ResourceLocation id() { return deferred.getId(); }
        @Override public boolean isBound() { return deferred.isBound(); }
        @Override public net.minecraft.core.Holder<? super R> holder() { return deferred; }
    }
}
