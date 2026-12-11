package io.github.muxue1230.mi.machines.gui.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** 画 PLC 程序图（数据见 PlcDiagram）：梯形图的左母线、触点、线圈、功能块方框，顺序功能图的步与转移。 */
final class PlcDiagramRenderer {
    static final int CW = 44, RH = 20, HEAD = 12, GAP = 6;
    static final int LINE = 0xFF404040, ON = 0xFF1F9E35, OFF = 0xFF8A8A8A, BOX_BG = 0xFFE4E4E4, STEP_ON = 0xFFB8E6B0;

    private PlcDiagramRenderer() {}

    static int height(CompoundTag data) {
        if (data == null) return 0;
        int h = 4;
        for (Tag t : data.getList("nets", Tag.TAG_COMPOUND)) h += HEAD + ((CompoundTag) t).getInt("h") * RH + GAP;
        return h;
    }

    static void render(GuiGraphics g, Font font, CompoundTag data, int px, int py, int pw, int ph, int scroll) {
        GuiDraw.panel(g, px, py, pw, ph);
        tiny(g, font, Component.translatable("mi.plc.diagram").getString(), px + 6, py + 4, GuiDraw.TEXT, pw - 12);
        g.enableScissor(px + 3, py + 12, px + pw - 3, py + ph - 3);
        int y = py + 14 - scroll;
        int x0 = px + 9;
        int maxX = px + pw - 5;
        ListTag nets = data.getList("nets", Tag.TAG_COMPOUND);
        if (nets.isEmpty()) tiny(g, font, Component.translatable("mi.plc.diagram_empty").getString(), px + 8, y + 4, OFF, pw - 16);
        int n = 0;
        for (Tag t : nets) {
            CompoundTag net = (CompoundTag) t;
            n++;
            int h = net.getInt("h");
            boolean sfc = net.getString("kind").equals("sfc");
            String head = sfc ? "SFC" : "N" + n + (net.getInt("line") > 0 ? "  · L" + net.getInt("line") : "");
            tiny(g, font, head, px + 5, y + 2, 0xFF6060A0, pw - 10);
            int top = y + HEAD;
            if (!sfc) g.fill(x0 - 2, top + 2, x0 - 1, top + h * RH - 2, LINE); // 左母线
            for (Tag v : net.getList("v", Tag.TAG_COMPOUND)) {
                CompoundTag vt = (CompoundTag) v;
                int vx = x0 + vt.getInt("x") * CW;
                g.fill(vx, top + vt.getInt("a") * RH + 13, vx + 1, top + vt.getInt("b") * RH + 14, LINE);
            }
            for (Tag c : net.getList("cells", Tag.TAG_COMPOUND)) cell(g, font, (CompoundTag) c, x0, top, maxX);
            y = top + h * RH + GAP;
        }
        g.disableScissor();
    }

    private static void cell(GuiGraphics g, Font font, CompoundTag c, int x0, int top, int maxX) {
        int cx = x0 + c.getInt("x") * CW, cy = top + c.getInt("y") * RH;
        if (cx >= maxX) return;
        String k = c.getString("k"), t = c.getString("t");
        int col = c.contains("s") ? (c.getBoolean("s") ? ON : OFF) : LINE;
        int wy = cy + 13;
        switch (k) {
            case "wire" -> hline(g, cx, cx + CW, wy, LINE);
            case "no", "nc", "p", "n" -> {
                int m = cx + CW / 2;
                hline(g, cx, m - 4, wy, LINE);
                hline(g, m + 4, cx + CW, wy, LINE);
                g.fill(m - 4, cy + 8, m - 3, cy + 19, col);
                g.fill(m + 3, cy + 8, m + 4, cy + 19, col);
                if (k.equals("nc")) for (int i = 0; i < 9; i++) g.fill(m + 2 - i * 5 / 9, cy + 9 + i, m + 3 - i * 5 / 9, cy + 10 + i, col);
                if (k.equals("p") || k.equals("n")) tiny(g, font, k.toUpperCase(), m - 2, cy + 11, col, 6);
                tiny(g, font, t, cx + 4, cy + 1, GuiDraw.TEXT, CW - 6);
            }
            case "coil", "ncoil", "set", "reset" -> {
                hline(g, cx, cx + 11, wy, LINE);
                g.drawString(font, "(", cx + 11, cy + 9, col, false);
                g.drawString(font, ")", cx + 20, cy + 9, col, false);
                String mark = switch (k) { case "ncoil" -> "/"; case "set" -> "S"; case "reset" -> "R"; default -> ""; };
                if (!mark.isEmpty()) tiny(g, font, mark, cx + 15, cy + 11, col, 6);
                tiny(g, font, t, cx + 4, cy + 1, GuiDraw.TEXT, Math.max(CW, maxX - cx - 4));
            }
            case "fb", "move", "act", "assign" -> {
                if (c.getInt("x") > 0) hline(g, cx, cx + 3, wy, LINE);
                int w = Math.min(maxX - cx - 4, Math.max(CW * 2, font.width(t) * 3 / 4 + 8));
                int bx = c.getInt("x") > 0 ? cx + 3 : cx;
                g.fill(bx, cy + 5, bx + w, cy + 19, k.equals("fb") ? col : LINE);
                g.fill(bx + 1, cy + 6, bx + w - 1, cy + 18, BOX_BG);
                tiny(g, font, t, bx + 3, cy + 9, GuiDraw.TEXT, w - 5);
            }
            case "step", "step0" -> {
                int w = Math.max(CW, font.width(t) * 3 / 4 + 10);
                boolean on = c.contains("s") && c.getBoolean("s");
                g.fill(cx, cy + 2, cx + w, cy + 17, LINE);
                g.fill(cx + 1, cy + 3, cx + w - 1, cy + 16, on ? STEP_ON : BOX_BG);
                if (k.equals("step0")) {
                    g.fill(cx + 2, cy + 4, cx + w - 2, cy + 5, LINE);
                    g.fill(cx + 2, cy + 14, cx + w - 2, cy + 15, LINE);
                }
                tiny(g, font, t, cx + 4, cy + 8, GuiDraw.TEXT, w - 6);
                g.fill(cx + 10, cy + 17, cx + 11, cy + RH + 2, LINE);
            }
            case "action" -> {
                g.fill(cx - 2, wy - 2, cx, wy - 1, LINE);
                int aw = Math.min(maxX - cx, CW * 3 - 2);
                g.fill(cx, cy + 5, cx + aw, cy + 17, LINE);
                g.fill(cx + 1, cy + 6, cx + aw - 1, cy + 16, BOX_BG);
                tiny(g, font, t, cx + 3, cy + 8, GuiDraw.TEXT, aw - 5);
            }
            case "trans" -> {
                g.fill(cx + 10, cy, cx + 11, cy + RH, LINE);
                g.fill(cx + 6, cy + 8, cx + 15, cy + 9, LINE);
                tiny(g, font, t, cx + 18, cy + 6, GuiDraw.TEXT, maxX - cx - 20);
            }
            default -> tiny(g, font, t, cx, cy + 6, GuiDraw.TEXT, maxX - cx);
        }
    }

    private static void hline(GuiGraphics g, int x1, int x2, int y, int color) {
        g.fill(x1, y, x2, y + 1, color);
    }

    /** 3/4 尺寸文字；maxW 是屏幕像素宽度。 */
    static void tiny(GuiGraphics g, Font font, String s, int x, int y, int color, int maxW) {
        if (s.isEmpty() || maxW <= 0) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, font.plainSubstrByWidth(s, maxW * 4 / 3), 0, 0, color, false);
        g.pose().popPose();
    }
}
