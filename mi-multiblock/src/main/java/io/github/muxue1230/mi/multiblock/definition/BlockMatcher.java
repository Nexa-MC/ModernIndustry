package io.github.muxue1230.mi.multiblock.definition;

import io.github.muxue1230.mi.api.multiblock.ModuleBlock;
import io.github.muxue1230.mi.api.multiblock.PortBlock;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.multiblock.Transform;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 单格谓词（多方块框架第 1、2 节）。匹配只比较方块和列出的属性，
 * 因此框架保留属性（formed、active）的变化永远不会让结构失效。
 */
public sealed interface BlockMatcher {
    boolean test(BlockState state, Transform transform);

    /** 用于错误报告的「期望」描述。 */
    String describe();

    /** 越小越先检查：具体方块先于标签，标签先于空气，让不匹配的情况尽早失败。 */
    int rarity();

    /** 是否登记到位置索引。「不检查」的格子不属于结构。 */
    default boolean indexed() {
        return true;
    }

    /** 空格：不检查。 */
    record Any() implements BlockMatcher {
        public boolean test(BlockState s, Transform t) { return true; }
        public String describe() { return "*"; }
        public int rarity() { return 9; }
        public boolean indexed() { return false; }
    }

    /** {@code .}：必须是空气。 */
    record Air() implements BlockMatcher {
        public boolean test(BlockState s, Transform t) { return s.isAir(); }
        public String describe() { return "minecraft:air"; }
        public int rarity() { return 5; }
    }

    /** {@code @}：控制器本身。 */
    record Controller(Block block) implements BlockMatcher {
        public boolean test(BlockState s, Transform t) { return s.is(block); }
        public String describe() { return id(block); }
        public int rarity() { return 0; }
    }

    record BlockIs(Block block) implements BlockMatcher {
        public boolean test(BlockState s, Transform t) { return s.is(block); }
        public String describe() { return id(block); }
        public int rarity() { return 1; }
    }

    record TagIs(TagKey<Block> tag) implements BlockMatcher {
        public boolean test(BlockState s, Transform t) { return s.is(tag); }
        public String describe() { return "#" + tag.location(); }
        public int rarity() { return 2; }
    }

    /** 方块 + 指定属性。方向类属性按以控制器朝北为基准书写，随结构旋转 / 镜像。 */
    record StateIs(Block block, Map<String, String> properties) implements BlockMatcher {
        public StateIs {
            properties = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(properties));
        }

        public boolean test(BlockState s, Transform t) {
            if (!s.is(block)) return false;
            for (var e : properties.entrySet()) {
                Property<?> p = block.getStateDefinition().getProperty(e.getKey());
                if (p == null) return false;
                String expected = e.getValue();
                if (p.getValueClass() == Direction.class) {
                    Direction d = Direction.byName(expected);
                    if (d != null) expected = t.rotateDirection(d).getSerializedName();
                }
                if (!expected.equals(valueName(s, p))) return false;
            }
            return true;
        }

        public String describe() {
            return id(block) + properties.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(",", "[", "]"));
        }

        public int rarity() { return 1; }

        private static <T extends Comparable<T>> String valueName(BlockState s, Property<T> p) {
            return p.getName(s.getValue(p));
        }
    }

    /** 此处可放这些类型的端口，否则按 orElse 匹配（通常是外壳）。 */
    record Port(Set<PortType> types, BlockMatcher orElse) implements BlockMatcher {
        public Port {
            types = Set.copyOf(types);
        }

        public boolean test(BlockState s, Transform t) {
            return isPort(s) || orElse.test(s, t);
        }

        public boolean isPort(BlockState s) {
            return s.getBlock() instanceof PortBlock pb && types.contains(pb.portType(s));
        }

        public String describe() {
            return "port" + types.stream().map(PortType::shortName).collect(Collectors.joining("|", "[", "]"))
                    + " / " + orElse.describe();
        }

        public int rarity() { return 3; }
    }

    /** 模块槽：放允许的功能模块；没有模块时按 orElse 匹配（默认空气）。 */
    record Slot(String name, Set<ResourceLocation> moduleTypes, BlockMatcher orElse) implements BlockMatcher {
        public Slot {
            moduleTypes = Set.copyOf(moduleTypes);
        }

        public boolean test(BlockState s, Transform t) {
            return isModule(s) || orElse.test(s, t);
        }

        public boolean isModule(BlockState s) {
            return s.getBlock() instanceof ModuleBlock mb && moduleTypes.contains(mb.moduleType(s));
        }

        public String describe() {
            return "slot:" + name + " / " + orElse.describe();
        }

        public int rarity() { return 3; }
    }

    record AnyOf(List<BlockMatcher> options) implements BlockMatcher {
        public AnyOf {
            options = List.copyOf(options);
        }

        public boolean test(BlockState s, Transform t) {
            for (BlockMatcher m : options) if (m.test(s, t)) return true;
            return false;
        }

        public String describe() {
            return options.stream().map(BlockMatcher::describe).collect(Collectors.joining(" | "));
        }

        public int rarity() { return 4; }
    }

    static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }
}
