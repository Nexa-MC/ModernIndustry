package io.github.muxue1230.mi.process;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 一条工艺的进度累加器：按 dt × speed 推进，速度可以是小数（欠压减速），不丢进度。
 * 设施逻辑每次 tick 调用 {@link #advance}，返回本次完成了几批。
 */
public final class ProcessProgress {
    private @Nullable ResourceLocation recipeId;
    private double progress;

    public @Nullable ResourceLocation recipeId() {
        return recipeId;
    }

    public double progress() {
        return progress;
    }

    /** 切换到另一条配方会清零进度。 */
    public void select(ResourceLocation recipe) {
        if (!recipe.equals(recipeId)) {
            recipeId = recipe;
            progress = 0;
        }
    }

    public void reset() {
        recipeId = null;
        progress = 0;
    }

    /**
     * @return 本次完成的批数（dt 很大时可能多于 1，例如超预算顺延或低频调度）
     */
    public int advance(int dt, double speed, int duration) {
        if (recipeId == null || duration <= 0) return 0;
        progress += dt * Math.max(0, speed);
        int done = (int) (progress / duration);
        progress -= done * (double) duration;
        return done;
    }

    public double fraction(int duration) {
        return duration <= 0 ? 0 : Math.min(1.0, progress / duration);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (recipeId != null) tag.putString("recipe", recipeId.toString());
        tag.putDouble("progress", progress);
        return tag;
    }

    public void load(CompoundTag tag) {
        recipeId = tag.contains("recipe") ? ResourceLocation.tryParse(tag.getString("recipe")) : null;
        progress = tag.getDouble("progress");
    }
}
