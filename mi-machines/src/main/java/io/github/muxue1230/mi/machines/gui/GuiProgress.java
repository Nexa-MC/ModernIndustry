package io.github.muxue1230.mi.machines.gui;

/** 设施逻辑向界面公开当前批次的进度。 */
public interface GuiProgress {
    /** @return 0–1；没有在做的批次时返回负数（界面不画进度箭头的填充） */
    double guiProgress();
}
