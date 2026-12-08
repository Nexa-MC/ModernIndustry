package io.github.muxue1230.mi.platform;

/**
 * 加载器无关的流体描述。平台实现据此注册流体（源 + 流动）、流体类型，以及可放置流体的方块和桶。
 *
 * @param name        注册名（不含命名空间），例如 "molten_pig_iron"
 * @param color       ARGB 着色，贴图共用原版水的灰度贴图
 * @param temperature 默认温度，0.1 K（外部模组注入且没有温度信息时使用）
 * @param density     kg/m³；气体为负值时会向上飘
 * @param viscosity   与原版一致的粘度（水 1000，岩浆 6000）
 * @param luminosity  0–15，熔融金属会发光
 * @param gaseous     气体：没有方块和桶，不能放置在世界里
 */
public record FluidSpec(String name, int color, int temperature, int density, int viscosity, int luminosity,
                        boolean gaseous) {
    public static FluidSpec liquid(String name, int rgb, int temperature, int density, int viscosity, int luminosity) {
        return new FluidSpec(name, 0xFF000000 | rgb, temperature, density, viscosity, luminosity, false);
    }

    public static FluidSpec gas(String name, int rgb, int temperature) {
        return new FluidSpec(name, 0xFF000000 | rgb, temperature, -1, 100, 0, true);
    }

    public boolean placeable() {
        return !gaseous;
    }
}
