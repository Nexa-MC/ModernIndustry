package io.github.muxue1230.mi.multiblock.world;

import net.minecraft.server.level.ServerLevel;

import java.util.IdentityHashMap;
import java.util.Map;

/** ServerLevel → {@link StructureWorld}。只在服务端主线程访问。 */
public final class StructureWorlds {
    private static final Map<ServerLevel, StructureWorld> WORLDS = new IdentityHashMap<>();

    private StructureWorlds() {}

    public static StructureWorld get(ServerLevel level) {
        return WORLDS.computeIfAbsent(level, StructureWorld::new);
    }

    public static StructureWorld getIfPresent(ServerLevel level) {
        return WORLDS.get(level);
    }

    public static void unload(ServerLevel level) {
        WORLDS.remove(level);
    }

    public static void clear() {
        WORLDS.clear();
    }
}
