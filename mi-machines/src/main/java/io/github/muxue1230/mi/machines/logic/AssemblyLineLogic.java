package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.machine.DataPointSink;
import io.github.muxue1230.mi.api.machine.ReasonCode;
import io.github.muxue1230.mi.api.multiblock.StructureContext;
import io.github.muxue1230.mi.api.multiblock.StructureLogic;
import io.github.muxue1230.mi.process.ProcessRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 自动装配线 {@code mi:assembly_line}（设施规格 4.3）：模块化，每段一个装配工位（1–8）。
 * 第 k 个工位做第 k 道工序，每道 4 s；工位少于工序时在最后一个工位做完剩余工序。
 * 基件和零件从物品进料口取（玩家用机械臂、传送带补料），成品进出料口。每个干活的工位 4 kW（LV）。
 */
public final class AssemblyLineLogic implements StructureLogic {
    public static final ResourceLocation TYPE = MiConstants.id("assembly_line");

    private final int stepTicks;
    private final long powerPerStation;
    private final AssemblyPipeline<RecipeHolder<ProcessRecipe>> pipeline;
    private @Nullable CompoundTag pending;

    public AssemblyLineLogic(CompoundTag p) {
        stepTicks = p.contains("step_ticks") ? p.getInt("step_ticks") : 80;
        powerPerStation = p.contains("power_per_station") ? p.getLong("power_per_station") : 4000;
        pipeline = new AssemblyPipeline<>(1, stepTicks);
    }

    @Override
    public int tickInterval() {
        return 5;
    }

    public AssemblyPipeline<RecipeHolder<ProcessRecipe>> pipeline() {
        return pipeline;
    }

    @Override
    public void onFormed(StructureContext ctx) {
        pipeline.resize(ctx.segmentCount());
    }

    @Override
    public void tick(StructureContext ctx, int dt) {
        pipeline.resize(ctx.segmentCount());
        RecipeManager rm = ctx.level().getRecipeManager();
        if (pending != null) {
            pipeline.load(pending, id -> {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                return rl == null ? null : rm.byKey(rl).filter(h -> h.value() instanceof ProcessRecipe)
                        .map(h -> {
                            @SuppressWarnings("unchecked") RecipeHolder<ProcessRecipe> r = (RecipeHolder<ProcessRecipe>) h;
                            return r;
                        }).orElse(null);
            });
            pending = null;
        }
        PortSet ports = PortSet.of(ctx);
        ReasonCode[] why = {ReasonCode.MISSING_INPUT};
        boolean changed = pipeline.tick(new AssemblyPipeline.Env<>() {
            @Override
            public @Nullable RecipeHolder<ProcessRecipe> startPiece() {
                RecipeHolder<ProcessRecipe> h = AssemblyRecipes.startable(rm, ports::countItems);
                if (h == null) return null;
                ProcessRecipe.ItemInput base = h.value().itemInputs().getFirst();
                ports.extractItems(base.ingredient(), base.count());
                return h;
            }

            @Override
            public int steps(RecipeHolder<ProcessRecipe> r) {
                return AssemblyRecipes.steps(r.value());
            }

            @Override
            public boolean takeParts(RecipeHolder<ProcessRecipe> r, int step) {
                ProcessRecipe.ItemInput in = r.value().itemInputs().get(step);
                if (ports.countItems(in.ingredient()) < in.count()) return false;
                ports.extractItems(in.ingredient(), in.count());
                return true;
            }

            @Override
            public boolean emit(RecipeHolder<ProcessRecipe> r) {
                ItemStack out = AssemblyRecipes.result(r.value());
                if (!PortSet.itemsFit(ports.itemOut, List.of(out))) {
                    why[0] = ReasonCode.OUTPUT_FULL;
                    return false;
                }
                PortSet.insertItem(ports.itemOut, out);
                return true;
            }

            @Override
            public boolean power(int working, int dt) {
                long need = powerPerStation * working * dt / 20;
                if (ports.storedEnergy(EnergyMedium.ELECTRIC) < need) {
                    why[0] = ReasonCode.NO_ENERGY;
                    return false;
                }
                ports.drawEnergy(EnergyMedium.ELECTRIC, need);
                return true;
            }
        }, dt);
        ports.autoPush();
        if (changed) ctx.markDirty();
        if (pipeline.working() > 0) {
            ctx.running();
            ctx.setActive(true);
        } else if (pipeline.pieces() > 0) {
            ctx.blocked(why[0]);
            ctx.setActive(true);
        } else {
            ctx.idle();
            ctx.setActive(false);
        }
    }

    @Override
    public void writeDataPoints(DataPointSink sink) {
        sink.put("stations", pipeline.size());
        sink.put("pieces", pipeline.pieces());
        sink.put("produced", pipeline.completed());
    }

    @Override
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("pipeline", pipeline.save(h -> h.id().toString()));
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        pending = tag.getCompound("pipeline");
    }
}
