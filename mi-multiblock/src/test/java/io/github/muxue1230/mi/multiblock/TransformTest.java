package io.github.muxue1230.mi.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** MB-01：8 种变换的坐标与方向映射。 */
class TransformTest {
    private static final BlockPos O = new BlockPos(10, 64, 10);

    @Test
    void northIsTheAuthoringFrame() {
        Transform t = new Transform(Direction.NORTH, false);
        // X+ = 西，Z+（向结构内部）= 南
        assertEquals(new BlockPos(9, 64, 10), t.apply(O, 1, 0, 0));
        assertEquals(new BlockPos(10, 64, 11), t.apply(O, 0, 0, 1));
        assertEquals(new BlockPos(10, 65, 10), t.apply(O, 0, 1, 0));
        assertEquals(Direction.WEST, t.rotateDirection(Direction.WEST));
    }

    @Test
    void rotationsAreConsistentForPositionsAndDirections() {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            for (boolean mirror : new boolean[]{false, true}) {
                Transform t = new Transform(f, mirror);
                // 图样里「X+ 方向」写作 west，「Z+ 方向」写作 south：变换后的方向必须与位置偏移一致
                assertEquals(t.apply(O, 1, 0, 0), O.relative(t.rotateDirection(Direction.WEST)), f + " mirror=" + mirror);
                assertEquals(t.apply(O, 0, 0, 1), O.relative(t.rotateDirection(Direction.SOUTH)), f + " mirror=" + mirror);
                // 深度方向永远背离控制器正面
                assertEquals(O.relative(f.getOpposite()), t.apply(O, 0, 0, 1));
            }
        }
    }

    @Test
    void mirrorTwiceIsIdentity() {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            Transform m = new Transform(f, true);
            Transform n = new Transform(f, false);
            BlockPos a = m.apply(O, 3, 2, 1);
            // 镜像只翻转 X：对 x 取反后再镜像回到原样
            assertEquals(n.apply(O, 3, 2, 1), m.apply(O, -3, 2, 1));
            assertEquals(a, n.apply(O, -3, 2, 1));
        }
    }
}
