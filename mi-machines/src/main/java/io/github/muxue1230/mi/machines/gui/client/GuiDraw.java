package io.github.muxue1230.mi.machines.gui.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.Fluid;

/**
 * 原版增强风格的界面绘制：面板、槽位的立体边框与原版一致（#C6C6C6 底、白色高光、深灰阴影），
 * 在此基础上加状态灯、渐变能量条、真实流体贴图的液位槽。全部用代码画，布局可随设施变化。
 */
public final class GuiDraw {
    public static final int BG = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADE = 0xFF555555, DARK = 0xFF373737, OUTLINE = 0xFF000000;
    public static final int SLOT = 0xFF8B8B8B, TEXT = 0xFF404040;

    private GuiDraw() {}

    /** 原版风格面板：黑色圆角描边 + 左上高光 + 右下阴影。 */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + 1, OUTLINE);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, OUTLINE);
        g.fill(x, y + 1, x + 1, y + h - 1, OUTLINE);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BG);
        g.fill(x + 1, y + 1, x + w - 3, y + 3, LIGHT);
        g.fill(x + 1, y + 1, x + 3, y + h - 3, LIGHT);
        g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, SHADE);
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, SHADE);
    }

    /** 凹陷框（槽位、液位槽、进度条底）：内容区 (x, y, w, h)，边框画在外面 1 像素。 */
    public static void inset(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x - 1, y - 1, x + w, y, DARK);
        g.fill(x - 1, y - 1, x, y + h, DARK);
        g.fill(x, y + h, x + w + 1, y + h + 1, LIGHT);
        g.fill(x + w, y, x + w + 1, y + h + 1, LIGHT);
        g.fill(x, y, x + w, y + h, fill);
    }

    public static void slot(GuiGraphics g, int x, int y) {
        inset(g, x, y, 16, 16, SLOT);
    }

    /** 状态灯：带高光的小圆点。 */
    public static void lamp(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y + 1, x + 7, y + 6, OUTLINE);
        g.fill(x + 1, y, x + 6, y + 7, OUTLINE);
        g.fill(x + 1, y + 1, x + 6, y + 6, color);
        g.fill(x + 2, y + 2, x + 3, y + 3, 0x80FFFFFF);
    }

    /** 横向条：从左到右按比例填充，上半亮、下半暗，像原版经验条那样有体积感。 */
    public static void hbar(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        inset(g, x, y, w, h, 0xFF2B2B2B);
        int fw = (int) Math.round(w * Math.max(0, Math.min(1, frac)));
        if (fw <= 0) return;
        g.fill(x, y, x + fw, y + h, color);
        g.fill(x, y, x + fw, y + Math.max(1, h / 3), brighten(color, 40));
        g.fill(x, y + h - 1, x + fw, y + h, brighten(color, -50));
    }

    /** 纵向液位槽：真实流体贴图按液位从底部铺上去，再加刻度线。 */
    public static void fluidGauge(GuiGraphics g, int x, int y, int w, int h, Fluid fluid, double frac) {
        inset(g, x, y, w, h, 0xFF2B2B2B);
        int fh = (int) Math.round(h * Math.max(0, Math.min(1, frac)));
        if (fluid != null && fh > 0) {
            MiPlatform.FluidSprite fs = MiPlatform.get().fluidSprite(fluid);
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(fs.texture());
            int tint = fs.tint();
            RenderSystem.setShaderColor(((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f,
                    ((tint >>> 24) == 0 ? 255 : (tint >>> 24)) / 255f);
            RenderSystem.enableBlend();
            int top = y + h - fh;
            for (int yy = y + h; yy > top; yy -= 16) {
                int th = Math.min(16, yy - top);
                for (int xx = x; xx < x + w; xx += 16) {
                    int tw = Math.min(16, x + w - xx);
                    g.enableScissor(xx, yy - th, xx + tw, yy);
                    g.blit(xx, yy - 16, 0, 16, 16, sprite);
                    g.disableScissor();
                }
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        for (int i = 1; i < 4; i++) {
            int ty = y + h - h * i / 4;
            g.fill(x, ty, x + (i == 2 ? w / 2 : w / 3), ty + 1, 0x60FFFFFF);
        }
    }

    /** 原版熔炉式进度箭头（22×15），按比例从左往右填充。 */
    public static void arrow(GuiGraphics g, int x, int y, double frac, int fill) {
        int[][] shape = arrowShape();
        int filled = (int) Math.round(22 * Math.max(0, Math.min(1, frac)));
        for (int[] r : shape) {
            int yy = y + r[0];
            g.fill(x + r[1], yy, x + r[2], yy + 1, SLOT);
            if (filled > r[1]) g.fill(x + r[1], yy, x + Math.min(r[2], filled), yy + 1, fill);
        }
    }

    private static int[][] arrowShape() {
        int[][] rows = new int[15][];
        for (int i = 0; i < 15; i++) {
            int d = Math.abs(i - 7);
            int head = 22 - d;
            rows[i] = d <= 2 ? new int[]{i, 0, head} : new int[]{i, 14, head};
        }
        return rows;
    }

    public static int brighten(int argb, int d) {
        int r = clamp(((argb >> 16) & 0xFF) + d), gg = clamp(((argb >> 8) & 0xFF) + d), b = clamp((argb & 0xFF) + d);
        return (argb & 0xFF000000) | (r << 16) | (gg << 8) | b;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
