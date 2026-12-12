package io.github.muxue1230.mi.machines.world;

import io.github.muxue1230.mi.core.config.MiServerConfig;
import io.github.muxue1230.mi.machines.MiBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 固体矿床（主规格 8.8）：世界按 regionChunks × regionChunks 区块分区，每区按概率有一个矿床。
 * 矿床是横跨若干区块的扁椭球矿体，位置、大小和品位只由世界种子决定；储量就是矿体里的矿石方块，挖完即尽。
 * 服务端配置 depositReserveMultiplier 按体积缩放矿体（半径乘立方根，最多 ×4 体积）；无限储量只对油藏生效。
 */
public final class OreDeposits {
    /**
     * @param regionChunks 分区边长（区块）
     * @param chance       每区有矿床的概率
     * @param minRadius    水平半径下限（格），竖直半轴为水平的 0.4 倍
     * @param density      矿体内矿石的比例
     */
    public record Type(String name, Supplier<? extends Block> block, int salt, int regionChunks, double chance,
                       int minY, int maxY, int minRadius, int maxRadius, double density, boolean graded,
                       @Nullable Supplier<? extends Block> deepslate, Host host) {
        /** 主世界矿床，没有深板岩变体。 */
        public Type(String name, Supplier<? extends Block> block, int salt, int regionChunks, double chance,
                    int minY, int maxY, int minRadius, int maxRadius, double density, boolean graded) {
            this(name, block, salt, regionChunks, chance, minY, maxY, minRadius, maxRadius, density, graded, null, Host.OVERWORLD);
        }

        /** 换成深板岩变体（矿体落在深板岩里的部分用）。 */
        public Type withDeepslate(Supplier<? extends Block> deepslate) {
            return new Type(name, block, salt, regionChunks, chance, minY, maxY, minRadius, maxRadius, density, graded, deepslate, host);
        }

        /** 换宿主维度（下界、末地矿床）。 */
        public Type in(Host host) {
            return new Type(name, block, salt, regionChunks, chance, minY, maxY, minRadius, maxRadius, density, graded, deepslate, host);
        }

        /**
         * 矿体里这一格原来的方块换成什么；不能替换返回 null。主世界：石头类换本体，深板岩类换深板岩变体并且品位上浮一档
         * （难度曲线规格 4.6，现实中深部矿体氧化少、品位更稳定）。
         */
        public @Nullable BlockState oreFor(BlockState here, int grade) {
            Block b;
            int g = grade;
            switch (host) {
                case OVERWORLD -> {
                    if (here.is(BlockTags.STONE_ORE_REPLACEABLES)) b = block.get();
                    else if (here.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)) {
                        b = deepslate != null ? deepslate.get() : block.get();
                        if (deepslate != null && graded) g = Math.min(3, grade + 1);
                    } else return null;
                }
                case NETHER -> {
                    if (!here.is(Blocks.NETHERRACK)) return null;
                    b = block.get();
                }
                case END -> {
                    if (!here.is(Blocks.END_STONE)) return null;
                    b = block.get();
                }
                default -> {
                    return null;
                }
            }
            BlockState ore = b.defaultBlockState();
            return ore.hasProperty(GradedOreBlock.GRADE) ? ore.setValue(GradedOreBlock.GRADE, g) : ore;
        }
    }

    /** 矿床所在的维度，决定替换哪种岩石；勘探器只报玩家所在维度的矿床。 */
    public enum Host { OVERWORLD, NETHER, END }

    /** 一个矿床实例。grade 1 贫、2 中、3 富；graded 为 false 的（石灰岩）恒为 2。 */
    public record Deposit(Type type, BlockPos center, double radius, double halfHeight, int grade) {
        /** 估算矿石方块数（体积 × 密度 × 平均边缘衰减）。 */
        public long estimatedBlocks() {
            return Math.round(4.0 / 3 * Math.PI * radius * radius * halfHeight * type.density() * 0.7);
        }

        /** 某点落在矿体里的概率（中心为 density，边缘降一半）；矿体外为 0。 */
        public double fill(int x, int y, int z) {
            double dx = (x - center.getX()) / radius, dz = (z - center.getZ()) / radius, dy = (y - center.getY()) / halfHeight;
            double d = dx * dx + dy * dy + dz * dz;
            return d > 1 ? 0 : type.density() * (1 - 0.5 * d);
        }
    }

    public static final List<Type> TYPES = new ArrayList<>();
    public static final Type SPHALERITE = add(new Type("sphalerite", MiBlocks.SPHALERITE_ORE, 11, 6, 0.55, -24, 40, 10, 22, 0.55, true).withDeepslate(MiBlocks.DEEPSLATE_SPHALERITE_ORE));
    public static final Type BAUXITE = add(new Type("bauxite", MiBlocks.BAUXITE_ORE, 12, 6, 0.6, 40, 80, 12, 26, 0.6, true).withDeepslate(MiBlocks.DEEPSLATE_BAUXITE_ORE));
    public static final Type FLUORITE = add(new Type("fluorite", MiBlocks.FLUORITE_ORE, 13, 8, 0.4, -48, 8, 6, 12, 0.5, true).withDeepslate(MiBlocks.DEEPSLATE_FLUORITE_ORE));
    public static final Type ROCK_SALT = add(new Type("rock_salt", MiBlocks.ROCK_SALT_ORE, 14, 6, 0.6, 20, 60, 12, 24, 0.7, true).withDeepslate(MiBlocks.DEEPSLATE_ROCK_SALT_ORE));
    public static final Type CHROMITE = add(new Type("chromite", MiBlocks.CHROMITE_ORE, 16, 9, 0.4, -56, 0, 8, 16, 0.5, true).withDeepslate(MiBlocks.DEEPSLATE_CHROMITE_ORE));
    public static final Type PENTLANDITE = add(new Type("pentlandite", MiBlocks.PENTLANDITE_ORE, 17, 8, 0.45, -40, 16, 8, 18, 0.5, true).withDeepslate(MiBlocks.DEEPSLATE_PENTLANDITE_ORE));
    public static final Type CASSITERITE = add(new Type("cassiterite", MiBlocks.CASSITERITE_ORE, 18, 7, 0.5, 0, 64, 8, 18, 0.5, true).withDeepslate(MiBlocks.DEEPSLATE_CASSITERITE_ORE));
    public static final Type MAGNETITE = add(new Type("magnetite", MiBlocks.MAGNETITE_ORE, 19, 6, 0.55, -40, 32, 10, 22, 0.6, true).withDeepslate(MiBlocks.DEEPSLATE_MAGNETITE_ORE));
    public static final Type HEMATITE = add(new Type("hematite", MiBlocks.HEMATITE_ORE, 20, 6, 0.55, 0, 72, 10, 24, 0.6, true).withDeepslate(MiBlocks.DEEPSLATE_HEMATITE_ORE));
    public static final Type CHALCOPYRITE = add(new Type("chalcopyrite", MiBlocks.CHALCOPYRITE_ORE, 21, 6, 0.5, -32, 40, 10, 20, 0.55, true).withDeepslate(MiBlocks.DEEPSLATE_CHALCOPYRITE_ORE));
    public static final Type BITUMINOUS_COAL = add(new Type("bituminous_coal", MiBlocks.BITUMINOUS_COAL_ORE, 22, 5, 0.6, 0, 80, 12, 28, 0.7, true).withDeepslate(MiBlocks.DEEPSLATE_BITUMINOUS_COAL_ORE));
    public static final Type CRYOLITE = add(new Type("cryolite", MiBlocks.CRYOLITE_ORE, 23, 14, 0.25, -24, 24, 5, 10, 0.5, true).withDeepslate(MiBlocks.DEEPSLATE_CRYOLITE_ORE));
    public static final Type LIMESTONE = add(new Type("limestone", MiBlocks.LIMESTONE, 15, 5, 0.7, 40, 90, 14, 30, 0.85, false));
    /** 下界硫矿床：下界岩里、岩浆海（y 31）上下；硫是低硬度矿物，石镐可挖。 */
    public static final Type NATIVE_SULFUR = add(new Type("native_sulfur", MiBlocks.NATIVE_SULFUR_ORE, 24, 6, 0.5, 12, 44, 8, 16, 0.5, true)
            .in(Host.NETHER));
    /** 末地铂族矿床：外岛末地石里，稀疏、单个矿床小，要钻石镐。 */
    public static final Type SPERRYLITE = add(new Type("sperrylite", MiBlocks.SPERRYLITE_ORE, 25, 10, 0.5, 45, 70, 4, 8, 0.45, true)
            .in(Host.END));

    private static Type add(Type t) {
        TYPES.add(t);
        return t;
    }

    public static @Nullable Type type(String name) {
        for (Type t : TYPES) if (t.name().equals(name)) return t;
        return null;
    }

    private OreDeposits() {}

    static long hash(long seed, int salt, int rx, int rz) {
        long h = seed ^ (salt * 0xD6E8FEB86659FD93L) ^ (rx * 0x9E3779B97F4A7C15L) ^ (rz * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    private static double unit(long h, int shift) {
        return ((h >>> shift) & 0xFFFF) / 65535.0;
    }

    /** 某分区的矿床；没有返回 null。 */
    public static @Nullable Deposit inRegion(long seed, Type t, int rx, int rz) {
        long h = hash(seed, t.salt(), rx, rz);
        if (unit(h, 0) >= t.chance()) return null;
        double scale = Math.cbrt(Math.max(0.05, Math.min(4, MiServerConfig.infiniteDeposits() ? 1 : MiServerConfig.depositReserveMultiplier)));
        int size = t.regionChunks() * 16;
        double r = Math.min(size / 2.0 - 1, (t.minRadius() + unit(h, 16) * (t.maxRadius() - t.minRadius())) * scale);
        double hh = Math.max(2, r * 0.4);
        // 矿体整个落在本区内，生成时只需看本区
        int margin = (int) Math.ceil(r);
        int cx = rx * size + margin + (int) (unit(h, 32) * Math.max(0, size - 2 * margin));
        int cz = rz * size + margin + (int) (unit(h, 48) * Math.max(0, size - 2 * margin));
        long h2 = hash(h, 7, rx, rz);
        int cy = t.minY() + (int) (unit(h2, 0) * (t.maxY() - t.minY()));
        double g = unit(h2, 16);
        int grade = !t.graded() ? 2 : g < 0.35 ? 1 : g < 0.8 ? 2 : 3;
        return new Deposit(t, new BlockPos(cx, cy, cz), r, hh, grade);
    }

    /** 包含方块坐标 (x, z) 这一列的分区里的矿床。 */
    public static @Nullable Deposit at(long seed, Type t, int x, int z) {
        int size = t.regionChunks() * 16;
        return inRegion(seed, t, Math.floorDiv(x, size), Math.floorDiv(z, size));
    }

    /** 以 (x, z) 为中心、半径 radius 格内最近的主世界矿床（任意类型），按水平距离。 */
    public static @Nullable Deposit nearest(long seed, int x, int z, int radius) {
        return nearest(seed, x, z, radius, Host.OVERWORLD);
    }

    /** 以 (x, z) 为中心、半径 radius 格内最近的某维度矿床（任意类型），按水平距离。 */
    public static @Nullable Deposit nearest(long seed, int x, int z, int radius, Host host) {
        Deposit best = null;
        double bestD = Double.MAX_VALUE;
        for (Type t : TYPES) {
            if (t.host() != host) continue;
            int size = t.regionChunks() * 16;
            for (int rx = Math.floorDiv(x - radius, size); rx <= Math.floorDiv(x + radius, size); rx++) {
                for (int rz = Math.floorDiv(z - radius, size); rz <= Math.floorDiv(z + radius, size); rz++) {
                    Deposit d = inRegion(seed, t, rx, rz);
                    if (d == null) continue;
                    double dist = Math.hypot(d.center().getX() - x, d.center().getZ() - z);
                    if (dist <= radius && dist < bestD) {
                        best = d;
                        bestD = dist;
                    }
                }
            }
        }
        return best;
    }

    /** 逐方块的随机数（决定矿体里这一格是不是矿石）。 */
    public static double noise(long seed, int salt, int x, int y, int z) {
        return unit(hash(seed ^ ((long) y * 0x632BE59BD9B4E019L), salt, x, z), 8);
    }
}
