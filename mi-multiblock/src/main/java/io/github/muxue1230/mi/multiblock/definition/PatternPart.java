package io.github.muxue1230.mi.multiblock.definition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 图样的一部分（固定结构的整体，或模块化结构的 head / 段 / tail）。
 * 内部为展开 repeat 之后的字符网格 [y][z][x]；{@link #cells} 已按「最易失败优先」排序。
 */
public final class PatternPart {
    private final char[][][] grid;
    private final int depth;
    private final List<Cell> cells;

    /**
     * @param grid      [y][z][x] 字符网格
     * @param originX   控制器在图样中的 X（非 head 部分传入 head 的值，以统一坐标系）
     * @param originY   控制器 Y
     * @param originZ   控制器 Z（相对 head 起点）
     * @param zStart    本部分相对 head 起点的 Z 偏移（段和 tail 在匹配时再追加偏移，这里传 0）
     */
    PatternPart(char[][][] grid, java.util.Map<Character, BlockMatcher> keys, int originX, int originY, int originZ) {
        this.grid = grid;
        int d = 0;
        List<Cell> list = new ArrayList<>();
        for (int y = 0; y < grid.length; y++) {
            for (int z = 0; z < grid[y].length; z++) {
                d = Math.max(d, z + 1);
                char[] row = grid[y][z];
                for (int x = 0; x < row.length; x++) {
                    char c = row[x];
                    BlockMatcher m = keys.get(c);
                    if (m == null || !m.indexed() && m instanceof BlockMatcher.Any) continue;
                    list.add(new Cell(x - originX, y - originY, z - originZ, c, m));
                }
            }
        }
        list.sort(Comparator.comparingInt(c -> c.matcher().rarity()));
        this.depth = d;
        this.cells = List.copyOf(list);
    }

    public int depth() {
        return depth;
    }

    public int height() {
        return grid.length;
    }

    public List<Cell> cells() {
        return cells;
    }

    char[][][] grid() {
        return grid;
    }
}
