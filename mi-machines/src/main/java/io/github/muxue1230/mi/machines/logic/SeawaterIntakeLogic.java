package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.machines.MiBlocks;
import io.github.muxue1230.mi.machines.MiFluids;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 大型海水取水口 {@code mi:seawater_intake}（规格 4.4 海晶 = 抗海洋生物附着材料，环境工程）：
 * 背面一整面海晶取水格栅泡在海里，每块贴着水源的格栅 500 mB/s 海水，吃电 3 J/mB（低扬程，约 1 bar），
 * 比海水泵（4 J/mB、1000 mB/s 一台）省电、量大。只在海洋、海滩群系里工作；所在区块水体中度污染起停抽。
 */
public final class SeawaterIntakeLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("seawater_intake");
    public static final ReasonCode NOT_OCEAN = ReasonCode.of("not_ocean");
    public static final ReasonCode NO_WATER = ReasonCode.of("intake_dry");
    public static final ReasonCode POLLUTED = ReasonCode.of("intake_polluted");
    static final int SCAN = 3;

    private final long ratePerScreen;
    private final long joulesPerMb;
    private @Nullable LongArrayList screens;
    private int wetScreens;
    private long pumped;

    public SeawaterIntakeLogic(CompoundTag p) {
        ratePerScreen = p.contains("rate_per_screen") ? p.getLong("rate_per_screen") : 500;
        joulesPerMb = p.contains("joules_per_mb") ? p.getLong("joules_per_mb") : 3;
    }

    @Override
    public void onFormed(StructureContext ctx) {
        screens = null;
    }

    @Override
    public int tickInterval() {
        return 20;
    }

    public int wetScreens() {
        return wetScreens;
    }

    /** 本结构的格栅位置：成型后第一次运行时在控制器周围找一次（成型当刻结构还没登记）。 */
    private @Nullable LongArrayList screens(StructureContext ctx) {
        if (screens != null) return screens;
        ServerLevel level = ctx.level();
        var world = StructureWorlds.getIfPresent(level);
        if (world == null) return null;
        BlockPos c = ctx.controllerPos();
        LongArrayList out = new LongArrayList();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-SCAN, -SCAN, -SCAN), c.offset(SCAN, SCAN, SCAN))) {
            if (!level.getBlockState(p).is(MiBlocks.INTAKE_SCREEN.get())) continue;
            var inst = world.structureAt(p);
            if (inst != null && inst.controller().getBlockPos().equals(c)) out.add(p.asLong());
        }
        if (out.isEmpty()) return null;
        screens = out;
        return out;
    }

    private static boolean wet(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (!level.isLoaded(n)) continue;
            var fs = level.getFluidState(n);
            if (fs.is(FluidTags.WATER) && fs.isSource()) return true;
        }
        return false;
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        ServerLevel level = ctx.level();
        LongArrayList list = screens(ctx);
        wetScreens = 0;
        if (list != null) for (int i = 0; i < list.size(); i++) if (wet(level, BlockPos.of(list.getLong(i)))) wetScreens++;
        var biome = level.getBiome(ctx.controllerPos());
        if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_BEACH)) {
            ctx.blocked(NOT_OCEAN);
            return;
        }
        if (wetScreens == 0) {
            ctx.blocked(NO_WATER);
            return;
        }
        if (io.github.muxue1230.mi.core.config.MiServerConfig.pollutionEnabled
                && io.github.muxue1230.mi.machines.env.Pollution.get(level).level(ctx.controllerPos(),
                io.github.muxue1230.mi.machines.env.PollutionMath.WATER) >= 2) {
            ctx.blocked(POLLUTED);
            return;
        }
        PortSet ports = PortSet.of(ctx);
        long want = io.github.muxue1230.mi.api.unit.FixedMath.mulDiv(ratePerScreen * wetScreens, dt, 20);
        TemperedFluid probe = seawater(want);
        if (!PortSet.fluidsFit(ports.fluidOut, List.of(probe))) {
            ctx.blocked(ReasonCode.OUTPUT_FULL);
            ports.autoPush();
            return;
        }
        long need = want * joulesPerMb;
        if (ports.storedEnergy(EnergyMedium.ELECTRIC) < need) {
            ctx.blocked(ReasonCode.NO_ENERGY);
            ports.autoPush();
            return;
        }
        ports.drawEnergy(EnergyMedium.ELECTRIC, need);
        PortSet.insertFluid(ports.fluidOut, probe);
        pumped += want;
        ports.autoPush();
        ctx.running();
        ctx.markDirty();
    }

    private static TemperedFluid seawater(long amount) {
        return new TemperedFluid(MiFluids.SEAWATER.get(), amount, Temperature.AMBIENT, io.github.muxue1230.mi.api.unit.Units.bar(1),
                TemperedFluid.DEFAULT_PURITY);
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("wet_screens", wetScreens);
        sink.put("produced", pumped);
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("pumped", pumped);
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        pumped = tag.getLong("pumped");
    }
}
