package io.github.muxue1230.mi.multiblock.definition;

/** 图样中的一格：相对控制器的坐标（图样空间）和匹配器。 */
public record Cell(int x, int y, int z, char key, BlockMatcher matcher) {
    public Cell shiftZ(int dz) {
        return dz == 0 ? this : new Cell(x, y, z + dz, key, matcher);
    }
}
