package io.github.muxue1230.mi.neoforge.client;

import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.multiblock.block.MiBlockStateProperties;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 成型外壳的连接纹理：每个面分成四个象限，按左右、上下、斜对角三个方向的邻居是否也是「已成型的同种外壳」
 * 选五种贴图之一的对应象限（四边框、无框、上下框、左右框、只有四角），整座结构的外表面就只在外轮廓有边框。
 * 未成型的方块保持原模型。邻居判断只看方块状态（客户端拿不到结构归属），相邻的两座同材质结构会连在一起。
 */
final class ConnectedCasingModel extends BakedModelWrapper<BakedModel> {
    /** 使用连接纹理的外壳方块。 */
    static final List<String> BLOCKS = List.of("machine_casing", "refractory_bricks", "coke_oven_bricks");
    private static final String[] TILES = {"all", "none", "h", "v", "corner"};
    private static final int ALL = 0, NONE = 1, H = 2, V = 3, CORNER = 4;
    /** 每个面 4 个象限 × 3 位，6 个面共 72 位，放进两个 long。 */
    private static final ModelProperty<long[]> MASK = new ModelProperty<>();

    /** quads[面][象限][贴图]。 */
    private final BakedQuad[][][] quads = new BakedQuad[6][4][TILES.length];
    /** 每个面每个象限的「水平、竖直」邻居方向。 */
    private static final Direction[][][] NEIGHBORS = new Direction[6][4][2];
    private final Block block;

    static {
        for (Direction face : Direction.values()) {
            Direction u = uDir(face), v = vDir(face);
            for (int q = 0; q < 4; q++) {
                int qu = q & 1, qv = q >> 1;
                NEIGHBORS[face.ordinal()][q][0] = qu == 0 ? u.getOpposite() : u;
                NEIGHBORS[face.ordinal()][q][1] = qv == 0 ? v.getOpposite() : v;
            }
        }
    }

    private ConnectedCasingModel(BakedModel original, Block block, TextureAtlasSprite[] sprites) {
        super(original);
        this.block = block;
        FaceBakery bakery = new FaceBakery();
        for (Direction face : Direction.values()) {
            for (int q = 0; q < 4; q++) {
                float u0 = (q & 1) * 8, v0 = (q >> 1) * 8;
                Vector3f[] box = box(face, u0, v0);
                for (int t = 0; t < TILES.length; t++) {
                    BlockElementFace ef = new BlockElementFace(face, -1, "#t", new BlockFaceUV(new float[]{u0, v0, u0 + 8, v0 + 8}, 0));
                    quads[face.ordinal()][q][t] = bakery.bakeQuad(box[0], box[1], ef, sprites[t], face, BlockModelRotation.X0_Y0, null, true);
                }
            }
        }
    }

    /** 纹理 u 增大的世界方向（与原版方块元素的默认 UV 一致）。 */
    private static Direction uDir(Direction face) {
        return switch (face) {
            case DOWN, UP, SOUTH -> Direction.EAST;
            case NORTH -> Direction.WEST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
        };
    }

    /** 纹理 v 增大的世界方向。 */
    private static Direction vDir(Direction face) {
        return switch (face) {
            case DOWN -> Direction.NORTH;
            case UP -> Direction.SOUTH;
            default -> Direction.DOWN;
        };
    }

    /** 面上 UV 区域 [u0,u0+8]×[v0,v0+8] 对应的元素包围盒（按原版默认 UV 公式反推）。 */
    private static Vector3f[] box(Direction face, float u0, float v0) {
        float u1 = u0 + 8, v1 = v0 + 8;
        return switch (face) {
            case DOWN -> new Vector3f[]{new Vector3f(u0, 0, 16 - v1), new Vector3f(u1, 0, 16 - v0)};
            case UP -> new Vector3f[]{new Vector3f(u0, 16, v0), new Vector3f(u1, 16, v1)};
            case NORTH -> new Vector3f[]{new Vector3f(16 - u1, 16 - v1, 0), new Vector3f(16 - u0, 16 - v0, 0)};
            case SOUTH -> new Vector3f[]{new Vector3f(u0, 16 - v1, 16), new Vector3f(u1, 16 - v0, 16)};
            case WEST -> new Vector3f[]{new Vector3f(0, 16 - v1, u0), new Vector3f(0, 16 - v0, u1)};
            case EAST -> new Vector3f[]{new Vector3f(16, 16 - v1, 16 - u1), new Vector3f(16, 16 - v0, 16 - u0)};
        };
    }

    private boolean joins(BlockAndTintGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.is(block) && s.hasProperty(MiBlockStateProperties.FORMED) && s.getValue(MiBlockStateProperties.FORMED);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        long[] mask = new long[2];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (Direction face : Direction.values()) {
            for (int q = 0; q < 4; q++) {
                Direction hd = NEIGHBORS[face.ordinal()][q][0], vd = NEIGHBORS[face.ordinal()][q][1];
                boolean h = joins(level, m.setWithOffset(pos, hd));
                boolean v = joins(level, m.setWithOffset(pos, vd));
                int tile;
                if (!h && !v) tile = ALL;
                else if (h && !v) tile = H;
                else if (!h) tile = V;
                else tile = joins(level, m.setWithOffset(pos, hd).move(vd)) ? NONE : CORNER;
                int bit = (face.ordinal() * 4 + q) * 3;
                mask[bit / 64] |= (long) tile << (bit % 64);
            }
        }
        return data.derive().with(MASK, mask).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType renderType) {
        long[] mask = data.get(MASK);
        if (mask == null || side == null) return mask == null ? super.getQuads(state, side, rand, data, renderType) : List.of();
        List<BakedQuad> out = new ArrayList<>(4);
        for (int q = 0; q < 4; q++) {
            int bit = (side.ordinal() * 4 + q) * 3;
            int tile = (int) ((mask[bit / 64] >>> (bit % 64)) & 7);
            out.add(quads[side.ordinal()][q][tile]);
        }
        return out;
    }

    /** 把这些外壳「已成型」状态的模型换成连接纹理版。 */
    static void wrap(Map<ModelResourceLocation, BakedModel> models, Function<Material, TextureAtlasSprite> sprites) {
        for (String name : BLOCKS) {
            Block block = BuiltInRegistries.BLOCK.get(MiConstants.id(name));
            TextureAtlasSprite[] tiles = new TextureAtlasSprite[TILES.length];
            for (int t = 0; t < TILES.length; t++) {
                tiles[t] = sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, MiConstants.id("block/" + name + "_ctm_" + TILES[t])));
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (!state.hasProperty(MiBlockStateProperties.FORMED) || !state.getValue(MiBlockStateProperties.FORMED)) continue;
                ModelResourceLocation key = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(state);
                BakedModel original = models.get(key);
                if (original != null) models.put(key, new ConnectedCasingModel(original, block, tiles));
            }
        }
    }
}
