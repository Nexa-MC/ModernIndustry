package io.github.muxue1230.mi.machines.logic;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.process.MiProcess;
import io.github.muxue1230.mi.process.ProcessRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * 装配配方：复用工艺配方格式，process = mi:assembly。
 * item_inputs 的第一项是基件，之后每一项是一道工序要装上的零件（按顺序）；item_outputs 的第一项是成品。
 */
public final class AssemblyRecipes {
    public static final ResourceLocation PROCESS = MiConstants.id("assembly");

    private AssemblyRecipes() {}

    /** 手工装配台能做的配方：工序全是紧固（或没写工序）；焊接、检测只能上装配线。 */
    public static List<RecipeHolder<ProcessRecipe>> all(RecipeManager rm) {
        List<RecipeHolder<ProcessRecipe>> out = new ArrayList<>();
        for (RecipeHolder<ProcessRecipe> h : line(rm)) {
            boolean manual = h.value().itemInputs().stream().allMatch(ProcessRecipe.ItemInput::consumed);
            for (ProcessRecipe.Operation o : h.value().operations()) if (!o.operation().getPath().equals("fastening")) manual = false;
            if (manual) out.add(h);
        }
        return out;
    }

    /** 全部装配配方。 */
    public static List<RecipeHolder<ProcessRecipe>> line(RecipeManager rm) {
        List<RecipeHolder<ProcessRecipe>> out = new ArrayList<>();
        for (RecipeHolder<ProcessRecipe> h : rm.getAllRecipesFor(MiProcess.TYPE.get())) {
            if (h.value().process().equals(PROCESS) && !h.value().itemInputs().isEmpty() && !h.value().itemOutputs().isEmpty()) out.add(h);
        }
        out.sort(Comparator.comparingInt((RecipeHolder<ProcessRecipe> h) -> -h.value().priority()).thenComparing(h -> h.id().toString()));
        return out;
    }

    public static int steps(ProcessRecipe r) {
        return r.itemInputs().size() - 1;
    }

    public static ItemStack result(ProcessRecipe r) {
        return r.itemOutputs().getFirst().stack().copy();
    }

    /** 第一个基件和全部零件都备齐的配方。 */
    public static @Nullable RecipeHolder<ProcessRecipe> startable(RecipeManager rm, ToIntFunction<Predicate<ItemStack>> count) {
        for (RecipeHolder<ProcessRecipe> h : all(rm)) {
            boolean ok = true;
            for (ProcessRecipe.ItemInput in : h.value().itemInputs()) {
                // 同一种零件在多道工序里出现时要累计
                int need = 0;
                for (ProcessRecipe.ItemInput o : h.value().itemInputs()) if (o.ingredient().equals(in.ingredient())) need += o.count();
                if (count.applyAsInt(in.ingredient()) < need) {
                    ok = false;
                    break;
                }
            }
            if (ok) return h;
        }
        return null;
    }
}
