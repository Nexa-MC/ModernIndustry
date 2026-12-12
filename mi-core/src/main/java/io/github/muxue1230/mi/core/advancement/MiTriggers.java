package io.github.muxue1230.mi.core.advancement;

import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** MI 的进度触发器。 */
public final class MiTriggers {
    public static final RegistryRef<StructureFormedTrigger> STRUCTURE_FORMED =
            MiRegistries.TRIGGERS.register("structure_formed", StructureFormedTrigger::new);

    private MiTriggers() {}

    public static void init() {
        // 触发静态初始化
    }

    /** 结构在 pos 成型：给附近的玩家触发 {@code mi:structure_formed}。 */
    public static void structureFormed(ServerLevel level, BlockPos pos, ResourceLocation structure) {
        double r2 = StructureFormedTrigger.RADIUS * StructureFormedTrigger.RADIUS;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= r2) {
                STRUCTURE_FORMED.get().trigger(p, structure);
            }
        }
    }
}
