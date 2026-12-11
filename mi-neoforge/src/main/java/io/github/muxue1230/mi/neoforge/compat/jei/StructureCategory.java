package io.github.muxue1230.mi.neoforge.compat.jei;

import io.github.muxue1230.mi.api.multiblock.ModuleBlock;
import io.github.muxue1230.mi.api.multiblock.PortBlock;
import io.github.muxue1230.mi.api.multiblock.PortType;
import io.github.muxue1230.mi.multiblock.MiMultiblock;
import io.github.muxue1230.mi.multiblock.block.ControllerBlockEntity;
import io.github.muxue1230.mi.multiblock.definition.BlockMatcher;
import io.github.muxue1230.mi.multiblock.definition.Cell;
import io.github.muxue1230.mi.multiblock.definition.SegmentDefinition;
import io.github.muxue1230.mi.multiblock.definition.StructureDefinition;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 多方块结构的搭建预览：上面逐层显示方块布局（每 2 秒翻一层，悬停看方块名），下面是材料清单与数量。
 * 模块化结构按最少段数展开，并注明可重复的段。
 */
class StructureCategory implements IRecipeCategory<StructureDefinition> {
    static final int W = 176, H = 166, VIEW_H = 104, MAT_Y = 128;
    private final IDrawable icon;
    private final Map<StructureDefinition, View> views = new IdentityHashMap<>();

    StructureCategory(IGuiHelper helper) {
        this.icon = helper.createDrawableItemLike(MiMultiblock.WRENCH.get());
    }

    @Override public RecipeType<StructureDefinition> getRecipeType() { return MiJeiPlugin.STRUCTURE; }
    @Override public Component getTitle() { return Component.translatable("mi.jei.structure"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    /** 预先算好的布局：按层分组的格子、包围盒、每格显示的物品。 */
    record View(List<List<Cell>> layers, int minX, int minZ, int w, int d, int cell, Map<Character, List<ItemStack>> display) {}

    private View view(StructureDefinition def) {
        return views.computeIfAbsent(def, StructureCategory::build);
    }

    private static View build(StructureDefinition def) {
        List<Cell> cells = def.layout(def.defaultSegmentCounts());
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Cell c : cells) {
            minX = Math.min(minX, c.x()); maxX = Math.max(maxX, c.x());
            minY = Math.min(minY, c.y()); maxY = Math.max(maxY, c.y());
            minZ = Math.min(minZ, c.z()); maxZ = Math.max(maxZ, c.z());
        }
        List<List<Cell>> layers = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) layers.add(new ArrayList<>());
        Map<Character, List<ItemStack>> display = new LinkedHashMap<>();
        for (Cell c : cells) {
            layers.get(c.y() - minY).add(c);
            display.computeIfAbsent(c.key(), k -> stacksOf(c.matcher()));
        }
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        int cell = Math.max(4, Math.min(16, Math.min((W - 4) / w, (VIEW_H - 12) / d)));
        return new View(layers, minX, minZ, w, d, cell, display);
    }

    /** 一种格子能放的方块（第一个用于预览图）。 */
    static List<ItemStack> stacksOf(BlockMatcher m) {
        Set<Block> blocks = new LinkedHashSet<>();
        collect(m, blocks);
        List<ItemStack> out = new ArrayList<>();
        for (Block b : blocks) {
            ItemStack s = new ItemStack(b);
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    private static void collect(BlockMatcher m, Set<Block> out) {
        switch (m) {
            case BlockMatcher.Controller c -> out.add(c.block());
            case BlockMatcher.BlockIs b -> out.add(b.block());
            case BlockMatcher.StateIs s -> out.add(s.block());
            case BlockMatcher.TagIs t -> BuiltInRegistries.BLOCK.getTag(t.tag()).ifPresent(set -> {
                for (Holder<Block> h : set) out.add(h.value());
            });
            case BlockMatcher.Port p -> {
                collect(p.orElse(), out);
                for (Block b : BuiltInRegistries.BLOCK) {
                    if (b instanceof PortBlock pb && p.types().contains(pb.portType(b.defaultBlockState()))) out.add(b);
                }
            }
            case BlockMatcher.Slot s -> {
                collect(s.orElse(), out);
                for (Block b : BuiltInRegistries.BLOCK) {
                    if (b instanceof ModuleBlock mb && s.moduleTypes().contains(mb.moduleType(b.defaultBlockState()))) out.add(b);
                }
            }
            case BlockMatcher.AnyOf a -> a.options().forEach(o -> collect(o, out));
            default -> {}
        }
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, StructureDefinition def, IFocusGroup focuses) {
        View v = view(def);
        b.addOutputSlot(W - 17, 1).setOutputSlotBackground().addItemStack(new ItemStack(def.controller()));
        // 材料：按格子种类计数，控制器另算
        Map<Character, Integer> counts = new LinkedHashMap<>();
        for (List<Cell> layer : v.layers()) {
            for (Cell c : layer) {
                if (c.matcher() instanceof BlockMatcher.Controller || v.display().get(c.key()).isEmpty()) continue;
                counts.merge(c.key(), 1, Integer::sum);
            }
        }
        List<Map.Entry<Character, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(Comparator.comparingInt((Map.Entry<Character, Integer> e) -> -e.getValue()));
        int i = 0;
        for (var e : entries) {
            if (i >= 18) break;
            List<ItemStack> stacks = v.display().get(e.getKey()).stream().map(s -> s.copyWithCount(e.getValue())).toList();
            BlockMatcher m = matcherOf(v, e.getKey());
            var slot = b.addInputSlot(1 + (i % 9) * 18, MAT_Y + 1 + (i / 9) * 18).setStandardSlotBackground().addItemStacks(stacks);
            if (m instanceof BlockMatcher.Port p) {
                slot.addRichTooltipCallback((view, t) -> t.add(Component.translatable("mi.jei.port_ok",
                        String.join(", ", p.types().stream().map(PortType::toString).toList())).withStyle(ChatFormatting.AQUA)));
            } else if (m instanceof BlockMatcher.Slot s) {
                slot.addRichTooltipCallback((view, t) -> t.add(Component.translatable("mi.jei.module_ok", s.name()).withStyle(ChatFormatting.AQUA)));
            }
            i++;
        }
    }

    private static BlockMatcher matcherOf(View v, char key) {
        for (List<Cell> layer : v.layers()) for (Cell c : layer) if (c.key() == key) return c.matcher();
        return new BlockMatcher.Any();
    }

    private static int layerIndex(View v) {
        return (int) ((System.currentTimeMillis() / 2000) % v.layers().size());
    }

    private int originX(View v) {
        return (W - v.w() * v.cell()) / 2;
    }

    @Override
    public void draw(StructureDefinition def, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        View v = view(def);
        var font = Minecraft.getInstance().font;
        g.drawString(font, font.plainSubstrByWidth(Component.translatable(ControllerBlockEntity.structureNameKey(def.id())).getString(), W - 22),
                0, 0, 0xFF404040, false);
        int li = layerIndex(v);
        g.drawString(font, Component.translatable("mi.jei.layer", li + 1, v.layers().size()), 0, 10, 0xFF707070, false);
        int ox = originX(v), oy = 22;
        g.fill(ox - 1, oy - 1, ox + v.w() * v.cell() + 1, oy + v.d() * v.cell() + 1, 0x30000000);
        float scale = v.cell() / 16f;
        for (Cell c : v.layers().get(li)) {
            List<ItemStack> stacks = v.display().get(c.key());
            if (stacks.isEmpty()) continue;
            int x = ox + (c.x() - v.minX()) * v.cell(), y = oy + (c.z() - v.minZ()) * v.cell();
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(scale, scale, 1);
            g.renderItem(stacks.get((int) ((System.currentTimeMillis() / 1000) % stacks.size())), 0, 0);
            g.pose().popPose();
            if (c.matcher() instanceof BlockMatcher.Controller) {
                g.renderOutline(x, y, v.cell(), v.cell(), 0xFFFFD700);
            }
        }
        if (def.isModular()) {
            List<String> segs = new ArrayList<>();
            for (SegmentDefinition s : def.segments()) segs.add(s.name() + " " + s.min() + "–" + s.max());
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("mi.jei.segments", String.join(", ", segs)).getString(), W),
                    0, MAT_Y - 11, 0xFF707070, false);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder t, StructureDefinition def, IRecipeSlotsView slots, double mouseX, double mouseY) {
        View v = view(def);
        int ox = originX(v), oy = 22;
        int cx = (int) Math.floor((mouseX - ox) / v.cell()) + v.minX();
        int cz = (int) Math.floor((mouseY - oy) / v.cell()) + v.minZ();
        if (mouseX < ox || mouseY < oy) return;
        for (Cell c : v.layers().get(layerIndex(v))) {
            if (c.x() == cx && c.z() == cz) {
                List<ItemStack> stacks = v.display().get(c.key());
                if (stacks.isEmpty()) return;
                t.add(stacks.getFirst().getHoverName());
                if (stacks.size() > 1) t.add(Component.literal("+" + (stacks.size() - 1)).withStyle(ChatFormatting.GRAY));
                return;
            }
        }
    }

}
