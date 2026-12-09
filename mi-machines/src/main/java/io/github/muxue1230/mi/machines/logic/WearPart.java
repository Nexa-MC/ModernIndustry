package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.core.machine.WearState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * 设施的一个耗损部件（颚板、内衬、轧辊……），写在结构 JSON 的 parameters.wear 里：
 * <pre>{@code
 * "wear": [
 *   { "part": "jaw_plate", "life": 5000, "per": "batch",
 *     "replace": { "item": "mi:jaw_plate", "count": 2 } },
 *   { "part": "lining", "life_hours": 100, "per": "running", "overheat": true,
 *     "replace": { "item": "mi:refractory_bricks", "count": 32 } }
 * ]
 * }</pre>
 * per = batch：每完成一批磨损 1；per = running：运行中每 tick 磨损 1。overheat = true 时，
 * 超过热模型的 overheat 温度按超限倍数加速（最多 10 倍）。手持 replace 的物品右键控制器即可更换（运行中也可以）。
 */
record WearPart(WearState state, boolean perBatch, boolean overheat, @Nullable Item replaceItem, int replaceCount) {
    static WearPart parse(CompoundTag t) {
        String name = t.getString("part");
        long life = t.contains("life_hours") ? Math.round(t.getDouble("life_hours") * 3600 * 20) : t.getLong("life");
        boolean perBatch = !"running".equals(t.getString("per"));
        Item item = null;
        int count = 1;
        if (t.contains("replace")) {
            CompoundTag r = t.getCompound("replace");
            ResourceLocation id = ResourceLocation.tryParse(r.getString("item"));
            Item found = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            item = found == Items.AIR ? null : found;
            count = Math.max(1, r.contains("count") ? r.getInt("count") : 1);
        }
        return new WearPart(new WearState(name.isEmpty() ? "part" : name, Math.max(1, life)), perBatch, t.getBoolean("overheat"), item, count);
    }

    String name() {
        return state.name();
    }
}
