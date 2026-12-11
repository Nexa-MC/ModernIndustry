package io.github.muxue1230.mi.machines.control;

/** 可以由控制器指定配方的设施（PLC 的 RECIPE 动作 / 「设施.recipe := n」）。 */
public interface RecipeSelectable {
    /** 0 = 自动（按优先级找能做的配方）；n ≥ 1 = 只做这台设施配方表里第 n 条。 */
    int selectedRecipe();

    void selectRecipe(int index);
}
