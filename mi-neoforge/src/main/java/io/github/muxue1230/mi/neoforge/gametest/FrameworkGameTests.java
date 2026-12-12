package io.github.muxue1230.mi.neoforge.gametest;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.data.DataMigrations;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.power.ChunkLoaderBlock;
import io.github.muxue1230.mi.machines.world.LegacyPlaceholderBlock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.build;
import static io.github.muxue1230.mi.neoforge.gametest.MultiblockGameTests.check;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.F;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.TEMPLATE;
import static io.github.muxue1230.mi.neoforge.gametest.MvpGameTests.form;
import static io.github.muxue1230.mi.neoforge.gametest.ProcessGameTests.put;

/** 多方块框架补全：存档迁移、遗留占位方块、区块加载器、性能剖析。 */
@GameTestHolder(MiConstants.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FrameworkGameTests {
    private FrameworkGameTests() {}

    /** 迁移链按版本逐步执行，缺的步骤跳过，降级数据不改。 */
    @GameTest(template = TEMPLATE)
    public static void dataMigrationChainRunsInOrder(GameTestHelper h) {
        DataMigrations.register("test_kind", 1, t -> t.putString("log", t.getString("log") + "a"));
        DataMigrations.register("test_kind", 3, t -> t.putString("log", t.getString("log") + "c"));
        CompoundTag old = new CompoundTag();
        check(h, DataMigrations.migrate("test_kind", old, 4) == 1, "没有版本号的数据按 v1 处理");
        check(h, old.getString("log").equals("ac"), "应依次执行 v1→v2、v3→v4，实际 " + old.getString("log"));
        check(h, old.getInt(MiConstants.DATA_VERSION_KEY) == 4, "迁移后版本号应为目标版本");
        CompoundTag newer = new CompoundTag();
        newer.putInt(MiConstants.DATA_VERSION_KEY, 9);
        DataMigrations.migrate("test_kind", newer, 4);
        check(h, newer.getInt(MiConstants.DATA_VERSION_KEY) == 9 && !newer.contains("log"), "降级加载不改数据");
        h.succeed();
    }

    /** 遗留占位方块：读入别的方块实体的旧数据，拆掉时掉出其中的物品。 */
    @GameTest(template = TEMPLATE)
    public static void legacyPlaceholderDropsStoredItems(GameTestHelper h) {
        BlockPos rel = new BlockPos(4, 2, 4);
        put(h, h.absolutePos(rel), MiBlocks.LEGACY_PLACEHOLDER.get().defaultBlockState());
        var be = (LegacyPlaceholderBlock.PlaceholderBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(rel));
        CompoundTag old = new CompoundTag();
        old.putString("id", "mi:removed_machine");
        ListTag items = new ListTag();
        var reg = h.getLevel().registryAccess();
        items.add(new ItemStack(Items.IRON_INGOT, 7).save(reg));
        CompoundTag nested = new CompoundTag();
        nested.put("slot", new ItemStack(Items.COPPER_INGOT, 3).save(reg));
        old.put("Items", items);
        old.put("buffer", nested);
        be.setLegacy(old);
        check(h, be.items(reg).size() == 2, "应认出 2 堆物品，实际 " + be.items(reg).size());
        h.getLevel().setBlock(h.absolutePos(rel), Blocks.AIR.defaultBlockState(), 3);
        h.runAfterDelay(2, () -> {
            int iron = 0, copper = 0;
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(rel)).inflate(2))) {
                if (e.getItem().is(Items.IRON_INGOT)) iron += e.getItem().getCount();
                if (e.getItem().is(Items.COPPER_INGOT)) copper += e.getItem().getCount();
            }
            check(h, iron == 7 && copper == 3, "拆掉应掉出 7 铁锭 + 3 铜锭，实际 " + iron + " / " + copper);
            h.succeed();
        });
    }

    /** 区块加载器：通电时 3×3 区块常驻，断电 2 秒后释放。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void chunkLoaderForcesChunksWhilePowered(GameTestHelper h) {
        BlockPos loader = new BlockPos(4, 2, 4);
        put(h, h.absolutePos(loader), MiPower.CHUNK_LOADER.get().defaultBlockState());
        put(h, h.absolutePos(loader.east()), ProcessGameTests.line(MiPower.LV_CABLE.get(), net.minecraft.core.Direction.Axis.X));
        put(h, h.absolutePos(loader.east(2)), MiPower.CREATIVE_GENERATOR.get().defaultBlockState());
        var level = h.getLevel();
        ChunkPos c = new ChunkPos(h.absolutePos(loader));
        ChunkPos corner = new ChunkPos(c.x + 1, c.z - 1);
        h.runAfterDelay(20, () -> {
            check(h, ChunkLoaderBlock.holds(level, corner), "通电后角上的区块应常驻");
            check(h, level.getForcedChunks().contains(corner.toLong()), "区块应在原版常驻列表里");
            put(h, h.absolutePos(loader.east(2)), Blocks.AIR.defaultBlockState());
            h.runAfterDelay(ChunkLoaderBlockAccess.GRACE + 30, () -> {
                check(h, !ChunkLoaderBlock.holds(level, corner), "断电后应释放");
                check(h, !level.getForcedChunks().contains(corner.toLong()), "断电后应解除常驻");
                h.succeed();
            });
        });
    }

    static final class ChunkLoaderBlockAccess {
        static final int GRACE = 40;
    }

    /** 性能剖析：结构运行后有耗时记录，可清零。 */
    @GameTest(template = TEMPLATE, timeoutTicks = 200)
    public static void profileRecordsStructureTicks(GameTestHelper h) {
        BlockPos ctrl = new BlockPos(4, 2, 2);
        ControllerBlockEntity be = build(h, "brick_furnace", ctrl, F, new int[0]);
        form(h, be, "砖砌熔炉");
        h.runAfterDelay(60, () -> {
            var inst = StructureWorlds.get(h.getLevel()).liveInstances().stream()
                    .filter(i -> i.controller() == be).findFirst().orElse(null);
            check(h, inst != null && inst.profTicks() > 0, "结构运行后应有耗时记录");
            inst.resetProfile();
            check(h, inst.profTicks() == 0 && inst.profNanos() == 0, "清零后统计应归零");
            h.succeed();
        });
    }
}
