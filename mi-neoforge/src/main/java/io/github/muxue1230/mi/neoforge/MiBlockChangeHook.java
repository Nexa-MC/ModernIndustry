package io.github.muxue1230.mi.neoforge;

import io.github.muxue1230.mi.platform.PlatformEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** {@link io.github.muxue1230.mi.neoforge.mixin.LevelChunkMixin} 的落点。 */
public final class MiBlockChangeHook {
    private static PlatformEvents events;

    private MiBlockChangeHook() {}

    static void install(PlatformEvents e) {
        events = e;
    }

    public static void onBlockChanged(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        PlatformEvents e = events;
        if (e != null && e.hasBlockChangeListeners()) e.fireBlockChanged(level, pos, oldState, newState);
    }
}
