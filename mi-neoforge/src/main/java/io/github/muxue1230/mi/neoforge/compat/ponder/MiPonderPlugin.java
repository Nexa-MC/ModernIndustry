package io.github.muxue1230.mi.neoforge.compat.ponder;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.MiTransport;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/** Ponder（可选前置）：对物品按 W 打开 3D 演示。只在装了 Ponder 时由客户端初始化加载本类。 */
public final class MiPonderPlugin implements PonderPlugin {
    public static void init() {
        PonderIndex.addPlugin(new MiPonderPlugin());
    }

    /** 开发用截图检查：打开某个物品的 Ponder 演示。 */
    public static void openForDev(ItemLike item) {
        net.createmod.catnip.gui.ScreenOpener.open(net.createmod.ponder.foundation.ui.PonderUI.of(new net.minecraft.world.item.ItemStack(item)));
    }

    @Override
    public String getModId() {
        return MiConstants.MOD_ID;
    }

    private static ResourceLocation id(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem());
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemLike> h = helper.withKeyFunction(MiPonderPlugin::id);
        h.forComponents(MiTransport.ROBOTIC_ARM.get(), MiTransport.CONVEYOR.get(), MiTransport.SORTER.get())
                .addStoryBoard("transport", MiPonderScenes::transport);
        h.forComponents(MiBlocks.FLUID_TANK_CONTROLLER.get(), MiBlocks.MACHINE_CASING.get())
                .addStoryBoard("fluid_tank", MiPonderScenes::fluidTank);
        h.forComponents(MiPower.WATER_PUMP.get(), MiLogistics.STEEL_FLUID_PIPE.get(), MiLogistics.COPPER_FLUID_PIPE.get(),
                        MiLogistics.LINED_FLUID_PIPE.get(), MiLogistics.INSULATED_STEEL_FLUID_PIPE.get(), MiPower.HEAT_TRACED_FLUID_PIPE.get())
                .addStoryBoard("pipes", MiPonderScenes::pipes);
        // 每座设施：对着控制器按 W 看逐层搭建（场景数据由 tools/gen_ponder.py 从结构定义生成）
        for (ResourceLocation key : BuiltInRegistries.BLOCK.keySet()) {
            if (!key.getNamespace().equals(MiConstants.MOD_ID) || !key.getPath().endsWith("_controller")) continue;
            String name = key.getPath().substring(0, key.getPath().length() - "_controller".length());
            if (MiPonderPlugin.class.getResource("/assets/mi/ponder/build_" + name + ".nbt") == null) continue;
            h.forComponents(BuiltInRegistries.BLOCK.get(key))
                    .addStoryBoard("build_" + name, (scene, util) -> MiPonderScenes.build(name, scene, util));
        }
    }
}
