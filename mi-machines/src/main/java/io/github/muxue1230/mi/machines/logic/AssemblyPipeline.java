package io.github.muxue1230.mi.machines.logic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * 装配流水线（设施规格 4.3）：n 个工位排成一列，装配配方 = 基件 + 有序工序。
 * 第 k 个工位做第 k 道工序；工位比工序少时，工件留在最后一个工位做完剩下的工序。
 * 工件做完一道工序就往下一个工位走（下一个工位空着才走），所以满载后每道工序的时间产出一件。
 * 不依赖 Minecraft 世界，手工装配台（1 个工位）和自动装配线共用。
 *
 * @param <R> 配方
 */
public final class AssemblyPipeline<R> {
    /** 外部环境：取料、出件、供能。 */
    public interface Env<R> {
        /** 工位 0 空着时开一件新的：取出基件，返回配方；没有可做的返回 null。 */
        @Nullable R startPiece();

        /** 配方的工序数（不含基件）。 */
        int steps(R recipe);

        /** 取出第 step（从 1 起）道工序的零件。@return 是否取到 */
        boolean takeParts(R recipe, int step);

        /** 成品出料。@return 是否放得下 */
        boolean emit(R recipe);

        /** 本次给 working 个正在干活的工位供能。@return 是否够 */
        boolean power(int working, int dt);
    }

    static final class Piece<R> {
        final R recipe;
        /** 已完成的工序数。 */
        int done;
        int progress;
        boolean working;

        Piece(R recipe) {
            this.recipe = recipe;
        }
    }

    private Piece<R>[] stations;
    private final int stepTicks;
    private long completed;

    @SuppressWarnings("unchecked")
    public AssemblyPipeline(int stations, int stepTicks) {
        this.stations = new Piece[Math.max(1, stations)];
        this.stepTicks = stepTicks;
    }

    @SuppressWarnings("unchecked")
    public void resize(int n) {
        n = Math.max(1, n);
        if (n == stations.length) return;
        Piece<R>[] next = new Piece[n];
        for (int i = 0; i < Math.min(n, stations.length); i++) next[i] = stations[i];
        // 缩短时，多出来的工件挤到最后一个工位（若已占用则丢弃进度，配方仍保留在被挤的那件上）
        for (int i = n; i < stations.length; i++) if (stations[i] != null && next[n - 1] == null) next[n - 1] = stations[i];
        stations = next;
    }

    public int size() {
        return stations.length;
    }

    public long completed() {
        return completed;
    }

    /** 流水线上的工件数。 */
    public int pieces() {
        int n = 0;
        for (Piece<R> p : stations) if (p != null) n++;
        return n;
    }

    public int working() {
        int n = 0;
        for (Piece<R> p : stations) if (p != null && p.working) n++;
        return n;
    }

    /** 第 i 个工位上工件的配方；空工位返回 null。 */
    public @Nullable R recipeAt(int i) {
        return stations[i] == null ? null : stations[i].recipe;
    }

    /** 第 i 个工位当前工序的进度（0–1）。 */
    public double stepFraction(int i) {
        return stations[i] == null || stepTicks <= 0 ? 0 : Math.min(1, (double) stations[i].progress / stepTicks);
    }

    /** 第 i 个工位上工件已完成的工序数；空工位返回 -1。 */
    public int doneAt(int i) {
        return stations[i] == null ? -1 : stations[i].done;
    }

    /** @return 本次是否有任何进展（用于判断能否休眠） */
    public boolean tick(Env<R> env, int dt) {
        boolean changed = false;
        int working = working();
        boolean powered = working == 0 || env.power(working, dt);
        int last = stations.length - 1;
        for (int i = last; i >= 0; i--) {
            Piece<R> p = stations[i];
            if (p == null) continue;
            int steps = env.steps(p.recipe);
            if (p.working) {
                if (!powered) continue;
                p.progress += dt;
                changed = true;
                if (p.progress >= stepTicks) {
                    p.working = false;
                    p.progress = 0;
                    p.done++;
                }
            }
            if (p.working) continue;
            if (p.done >= steps) {
                if (env.emit(p.recipe)) {
                    stations[i] = null;
                    completed++;
                    changed = true;
                }
                continue;
            }
            int target = Math.min(p.done, last); // 第 done+1 道工序在第 done 个工位（从 0 计）
            if (i < target) {
                if (stations[i + 1] == null) {
                    stations[i + 1] = p;
                    stations[i] = null;
                    changed = true;
                }
            } else if (env.takeParts(p.recipe, p.done + 1)) {
                p.working = true;
                changed = true;
            }
        }
        if (stations[0] == null) {
            R r = env.startPiece();
            if (r != null) {
                stations[0] = new Piece<>(r);
                changed = true;
                Piece<R> p = stations[0];
                if (env.steps(r) > 0 && env.takeParts(r, 1)) p.working = true;
            }
        }
        return changed;
    }

    public CompoundTag save(Function<R, String> id) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (int i = 0; i < stations.length; i++) {
            Piece<R> p = stations[i];
            if (p == null) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("station", i);
            t.putString("recipe", id.apply(p.recipe));
            t.putInt("done", p.done);
            t.putInt("progress", p.progress);
            t.putBoolean("working", p.working);
            list.add(t);
        }
        tag.put("pieces", list);
        tag.putLong("completed", completed);
        return tag;
    }

    public void load(CompoundTag tag, Function<String, @Nullable R> byId) {
        java.util.Arrays.fill(stations, null);
        for (Tag e : tag.getList("pieces", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            R r = byId.apply(t.getString("recipe"));
            int i = t.getInt("station");
            if (r == null || i < 0) continue;
            Piece<R> p = new Piece<>(r);
            p.done = t.getInt("done");
            p.progress = t.getInt("progress");
            p.working = t.getBoolean("working");
            stations[Math.min(i, stations.length - 1)] = p;
        }
        completed = tag.getLong("completed");
    }
}
