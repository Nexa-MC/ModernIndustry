package io.github.muxue1230.mi.multiblock;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.multiblock.StructureApi;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureListener;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.multiblock.StructureLogicFactory;
import io.github.muxue1230.mi.core.MiCore;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** {@link StructureApi} 的实现：业务逻辑绑定与结构事件。 */
public final class StructureApiImpl implements StructureApi {
    /** 什么也不做的逻辑：结构可以成型、被索引，但不加工。必须先于 INSTANCE 初始化。 */
    public static final ResourceLocation NOOP = MiConstants.id("noop");

    public static final StructureApiImpl INSTANCE = new StructureApiImpl();

    private final Map<ResourceLocation, StructureLogicFactory> bound = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, StructureLogicFactory> types = new ConcurrentHashMap<>();
    private final List<StructureListener> listeners = new CopyOnWriteArrayList<>();

    private StructureApiImpl() {
        types.put(NOOP, params -> new NoopLogic());
    }

    @Override
    public void bindLogic(ResourceLocation structureId, StructureLogicFactory factory) {
        if (bound.putIfAbsent(structureId, factory) != null) {
            throw new IllegalStateException("结构 " + structureId + " 已绑定逻辑，不能重复绑定");
        }
    }

    @Override
    public void registerLogicType(ResourceLocation logicType, StructureLogicFactory factory) {
        if (types.putIfAbsent(logicType, factory) != null) {
            throw new IllegalStateException("结构逻辑类型 " + logicType + " 重复注册");
        }
    }

    @Override
    public void addListener(StructureListener listener) {
        listeners.add(listener);
    }

    /** 逻辑解析顺序：代码绑定 > JSON 的 logic 字段 > noop。 */
    public StructureLogic createLogic(StructureDefinition def) {
        StructureLogicFactory f = bound.get(def.id());
        if (f == null && def.logic().isPresent()) {
            f = types.get(def.logic().get());
            if (f == null) MiCore.LOGGER.warn("结构 {} 引用了未注册的逻辑类型 {}，改用 noop", def.id(), def.logic().get());
        }
        if (f == null) f = types.get(NOOP);
        return f.create(def.parameters().copy());
    }

    public void fireFormed(ServerLevel level, BlockPos pos, ResourceLocation id) {
        for (var l : listeners) l.onFormed(level, pos, id);
    }

    public void fireInvalidated(ServerLevel level, BlockPos pos, ResourceLocation id) {
        for (var l : listeners) l.onInvalidated(level, pos, id);
    }

    public void fireDismantled(ServerLevel level, BlockPos pos, ResourceLocation id) {
        for (var l : listeners) l.onDismantled(level, pos, id);
    }

    static final class NoopLogic implements StructureLogic {
        @Override
        public void tick(StructureContext ctx, int dt) {
            ctx.idle();
        }

        @Override
        public int tickInterval() {
            return 20;
        }
    }
}
