package io.github.muxue1230.mi.logistics;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager;
import io.github.muxue1230.mi.platform.MiPlatform;

/** mi-logistics 的初始化：流体热物性数据。管道、储罐、传送带在后续里程碑加入。 */
public final class MiLogistics {
    private MiLogistics() {}

    public static void init() {
        MiPlatform.get().events().registerServerReloadListener(MiConstants.id("fluid_properties"), FluidPropertiesManager.INSTANCE);
    }
}
