package io.github.muxue1230.mi.api.multiblock;

import net.minecraft.resources.ResourceLocation;

/** 多方块框架对外入口，经 {@link io.github.muxue1230.mi.api.MiApi#structures()} 获取。 */
public interface StructureApi {
    /** 把结构 ID 绑定到业务逻辑工厂；结构本身在数据包里定义。优先级高于 JSON 中的 logic 字段。 */
    void bindLogic(ResourceLocation structureId, StructureLogicFactory factory);

    /** 注册一种可在结构 JSON 的 {@code logic} 字段中引用的通用逻辑类型。 */
    void registerLogicType(ResourceLocation logicType, StructureLogicFactory factory);

    /** 添加结构事件监听器（成型、失效、拆除）。 */
    void addListener(StructureListener listener);
}
