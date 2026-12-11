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
 * 多方块结构的搭建预览：上面是可拖动旋转、滚轮缩放的 3D 模型，可逐层查看（只显示到选中层，选中层以上隐藏），
 * 下面是材料清单与数量。模块化结构按最少段数展开，并注明可重复的段。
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

    /** 预先算好的布局：按层分组的格子、包围盒、每格显示的物品；外加玩家调整的视角（每座结构各自记住）。 */
    static final class View {
        final List<List<Cell>> layers;
        final int minX, minY, minZ, w, h, d;
        final Map<Character, List<ItemStack>> display;
        float yaw = 225, pitch = 30, zoom = 1;
        /** -1 = 显示全部层；否则只显示到这一层。 */
        int layer = -1;
        /** 玩家拖动过之后就不再自动旋转。 */
        boolean touched;

        View(List<List<Cell>> layers, int minX, int minY, int minZ, int w, int h, int d, Map<Character, List<ItemStack>> display) {
            this.layers = layers;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.w = w;
            this.h = h;
            this.d = d;
            this.display = display;
        }

        List<List<Cell>> layers() { return layers; }
        Map<Character, List<ItemStack>> display() { return display; }
    }

    /** 3D 视图区域（相对配方左上角）。 */
    static final int VIEW_Y = 20, VIEW_BOTTOM = MAT_Y - 13;
    /** 选层按钮：上一层、下一层、全部。 */
    static final int BTN_Y = 9, BTN_PREV_X = W - 64, BTN_NEXT_X = W - 52, BTN_ALL_X = W - 40, BTN_W = 11, BTN_ALL_W = 18;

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
        return new View(layers, minX, minY, minZ, maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1, display);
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
        // 查控制器的用途（U）也能找到这一页
        b.addInvisibleIngredients(mezz.jei.api.recipe.RecipeIngredientRole.INPUT).addItemStack(new ItemStack(def.controller()));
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

    @Override
    public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder b, StructureDefinition def, IFocusGroup focuses) {
        View v = view(def);
        b.addGuiEventListener(new mezz.jei.api.gui.inputs.IJeiGuiEventListener() {
            @Override
            public net.minecraft.client.gui.navigation.ScreenRectangle getArea() {
                return new net.minecraft.client.gui.navigation.ScreenRectangle(0, 0, W, VIEW_BOTTOM);
            }

            @Override
            public boolean mouseClicked(double x, double y, int button) {
                if (y < BTN_Y || y >= BTN_Y + 10) return y >= VIEW_Y;
                int n = v.layers().size();
                if (x >= BTN_PREV_X && x < BTN_PREV_X + BTN_W) v.layer = v.layer < 0 ? n - 1 : Math.max(0, v.layer - 1);
                else if (x >= BTN_NEXT_X && x < BTN_NEXT_X + BTN_W) v.layer = v.layer < 0 ? 0 : (v.layer + 1 >= n ? -1 : v.layer + 1);
                else if (x >= BTN_ALL_X && x < BTN_ALL_X + BTN_ALL_W) v.layer = -1;
                else return false;
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                return true;
            }

            @Override
            public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
                if (y < VIEW_Y) return false;
                v.touched = true;
                v.yaw += (float) dx * 2.5f;
                v.pitch = net.minecraft.util.Mth.clamp(v.pitch + (float) dy * 2.5f, -89, 89);
                return true;
            }

            @Override
            public boolean mouseScrolled(double x, double y, double sx, double sy) {
                if (y < VIEW_Y) return false;
                v.zoom = net.minecraft.util.Mth.clamp(v.zoom * (float) Math.pow(1.15, sy), 0.4f, 4f);
                return true;
            }
        });
    }

    @Override
    public void draw(StructureDefinition def, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        View v = view(def);
        var font = Minecraft.getInstance().font;
        g.drawString(font, font.plainSubstrByWidth(Component.translatable(ControllerBlockEntity.structureNameKey(def.id())).getString(), W - 22),
                0, 0, 0xFF404040, false);
        Component layerText = v.layer < 0 ? Component.translatable("mi.jei.layer_all", v.layers().size())
                : Component.translatable("mi.jei.layer", v.layer + 1, v.layers().size());
        g.drawString(font, layerText, 0, 10, 0xFF707070, false);
        button(g, font, BTN_PREV_X, BTN_W, "<", mouseX, mouseY);
        button(g, font, BTN_NEXT_X, BTN_W, ">", mouseX, mouseY);
        button(g, font, BTN_ALL_X, BTN_ALL_W, "∀", mouseX, mouseY);
        g.fill(0, VIEW_Y, W, VIEW_BOTTOM, 0x30000000);
        render3d(g, v);
        g.drawString(font, Component.translatable("mi.jei.drag_hint"), 2, VIEW_BOTTOM - 9, 0x80FFFFFF, false);
        if (def.isModular()) {
            List<String> segs = new ArrayList<>();
            for (SegmentDefinition s : def.segments()) segs.add(s.name() + " " + s.min() + "–" + s.max());
            g.drawString(font, font.plainSubstrByWidth(Component.translatable("mi.jei.segments", String.join(", ", segs)).getString(), W),
                    0, MAT_Y - 11, 0xFF707070, false);
        }
    }

    private static void button(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int w, String label, double mx, double my) {
        boolean hover = mx >= x && mx < x + w && my >= BTN_Y && my < BTN_Y + 10;
        g.fill(x, BTN_Y, x + w, BTN_Y + 10, 0xFF373737);
        g.fill(x, BTN_Y, x + w - 1, BTN_Y + 9, hover ? 0xFFA8A8B8 : 0xFF8B8B8B);
        g.drawCenteredString(font, label, x + w / 2, BTN_Y + 1, 0xFFFFFFFF);
    }

    /** 方块状态：多种可选方块时每秒轮换；控制器朝北（结构定义的正面）。 */
    private static net.minecraft.world.level.block.state.BlockState stateOf(View v, Cell c) {
        List<ItemStack> stacks = v.display().get(c.key());
        if (stacks.isEmpty()) return null;
        ItemStack st = stacks.get((int) ((System.currentTimeMillis() / 1000) % stacks.size()));
        Block block = Block.byItem(st.getItem());
        if (block == Blocks.AIR) return null;
        var state = block.defaultBlockState();
        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.NORTH);
        }
        return state;
    }

    private static void render3d(GuiGraphics g, View v) {
        var mc = Minecraft.getInstance();
        if (!v.touched) v.yaw = 225 + (System.currentTimeMillis() % 36000) / 100f;
        int top = v.layer < 0 ? v.layers().size() - 1 : v.layer;
        float diag = (float) Math.sqrt(v.w * v.w + v.d * v.d + v.h * v.h);
        float scale = Math.min(W, VIEW_BOTTOM - VIEW_Y) / Math.max(1, diag) * v.zoom;
        // 视口裁剪：GuiGraphics 的裁剪用屏幕坐标，要加上 JEI 给配方的平移
        var m = g.pose().last().pose();
        int ox = (int) m.m30(), oy = (int) m.m31();
        g.flush();
        g.enableScissor(ox, oy + VIEW_Y, ox + W, oy + VIEW_BOTTOM);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(W / 2f, (VIEW_Y + VIEW_BOTTOM) / 2f, 200);
        pose.scale(scale, -scale, scale);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(v.pitch));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(v.yaw));
        pose.translate(-v.w / 2f, -v.h / 2f, -v.d / 2f);
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        var dispatcher = mc.getBlockRenderer();
        var buffers = g.bufferSource();
        var rand = net.minecraft.util.RandomSource.create(42);
        for (int li = 0; li <= top; li++) {
            for (Cell c : v.layers().get(li)) {
                var state = stateOf(v, c);
                if (state == null) continue;
                pose.pushPose();
                pose.translate(c.x() - v.minX, c.y() - v.minY, c.z() - v.minZ);
                var model = dispatcher.getBlockModel(state);
                for (var rt : model.getRenderTypes(state, rand, net.neoforged.neoforge.client.model.data.ModelData.EMPTY)) {
                    dispatcher.getModelRenderer().renderModel(pose.last(),
                            buffers.getBuffer(net.neoforged.neoforge.client.RenderTypeHelper.getEntityRenderType(rt, false)),
                            state, model, 1f, 1f, 1f, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                            net.neoforged.neoforge.client.model.data.ModelData.EMPTY, rt);
                }
                pose.popPose();
            }
        }
        g.flush();
        pose.popPose();
        g.disableScissor();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
    }

}
