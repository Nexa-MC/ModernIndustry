package io.github.muxue1230.mi.machines.gui.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * PLC 程序图的全屏查看：梯形图、功能块、顺序功能图，跟着运行状态实时变色（通电的触点、线圈、活动步是绿色）。
 * 设备界面不关（服务端菜单还开着，数据照常同步），Esc 或「返回」回到设备界面。
 */
public class PlcDiagramScreen extends Screen {
    private final DeviceScreen parent;
    private double scroll;

    public PlcDiagramScreen(DeviceScreen parent) {
        super(Component.translatable("mi.plc.diagram"));
        this.parent = parent;
    }

    private int panelW() {
        return Math.min(width - 20, 480);
    }

    @Override
    protected void init() {
        int x = (width - panelW()) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(x + panelW() - 64, height - 26, 64, 18).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = (width - panelW()) / 2;
        int h = height - 40;
        var data = parent.diagram();
        if (data == null) {
            onClose();
            return;
        }
        int max = Math.max(0, PlcDiagramRenderer.height(data) - h + 16);
        scroll = Math.min(scroll, max);
        PlcDiagramRenderer.render(g, font, data, x, 10, panelW(), h, (int) scroll);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, scroll - dy * 18);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
