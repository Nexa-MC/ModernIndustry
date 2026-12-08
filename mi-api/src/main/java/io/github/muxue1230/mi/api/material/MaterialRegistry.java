package io.github.muxue1230.mi.api.material;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Optional;

/** 材料与形态的查询入口。启动时冻结，之后只读。 */
public interface MaterialRegistry {
    Optional<Material> material(ResourceLocation id);

    Collection<? extends Material> materials();

    Optional<MaterialForm> form(ResourceLocation id);

    Collection<MaterialForm> forms();
}
